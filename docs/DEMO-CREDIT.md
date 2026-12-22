# Guide de démonstration — E-Bank Suite V2

Ce guide suit, dans l'ordre, la démonstration demandée dans le sujet (section 3). Comptez 10 à 15 minutes.

> Les données sont en mémoire (H2). **Redémarrez `credit-service` avant la démo** pour repartir de zéro.

---

## 1. Préparation

### 1.1 Infrastructure

```powershell
docker compose up -d
```

Attendez que <http://localhost:8080/realms/ebank-realm> réponde (environ 30 secondes).

### 1.2 Compilation et démarrage

```powershell
mvn clean package -DskipTests
```

Puis un terminal par service, dans cet ordre :

```powershell
java -jar discovery-service/target/discovery-service-0.0.1-SNAPSHOT.jar
java -jar customer-service/target/customer-service-0.0.1-SNAPSHOT.jar
java -jar ebank-service/target/ebank-service-0.0.1-SNAPSHOT.jar
java -jar credit-service/target/credit-service-0.0.1-SNAPSHOT.jar
java -jar analytics-service/target/analytics-service-0.0.1-SNAPSHOT.jar
java -jar ebank-bot/target/ebank-bot-0.0.1-SNAPSHOT.jar      # variables OPENAI / TELEGRAM / DISCORD requises
java -jar gateway-service/target/gateway-service-0.0.1-SNAPSHOT.jar
```

```powershell
cd angular-front
npm install
npm start
```

### 1.3 Vérifications avant de commencer

| URL | Ce qu'on doit voir |
|---|---|
| <http://localhost:8761> | tous les services **UP**, dont `CREDIT-SERVICE` et `ANALYTICS-SERVICE` |
| <http://localhost:8080> | console Keycloak (`admin` / `admin`), realm `ebank-realm`, 3 utilisateurs |
| <http://localhost:4200> | redirection vers la page de connexion Keycloak |

### 1.4 Comptes (mot de passe `1234`)

| Utilisateur | Rôle | Client E-Bank |
|---|---|---|
| `client1` | CLIENT | n° 1 |
| `client2` | CLIENT | n° 2 |
| `conseiller1` | CONSEILLER | — |

Ouvrez **deux navigateurs** (ou une fenêtre normale et une fenêtre privée) : l'un pour `client1`, l'autre pour `conseiller1`.

---

## 2. Scénario principal

| # | Action | Résultat attendu | Phrase à dire |
|---|---|---|---|
| 1 | Navigateur A : ouvrir <http://localhost:4200>, se connecter avec `client1` | Page d'accueil « Bonjour Marouane Client », menus client uniquement | « La connexion passe par Keycloak en OpenID Connect, avec PKCE. » |
| 2 | *Nouvelle demande* : 12000, 36 mois → *Continuer* → *Confirmer le dépôt* | Référence `CRD-…`, statut En attente | « Dépôt Angular : le client confirme puis reçoit sa référence. » |
| 3 | *Lier Telegram* → *Générer un code* | Commande `/link 123456` affichée | « L'association se fait depuis une session authentifiée. » |
| 4 | Dans Telegram, envoyer `/link 123456` au bot | « ✅ Ce chat est maintenant associé… » ; la page Angular passe à « Compte Telegram associé » | « Le code prouve que le chat appartient bien à ce client. » |
| 5 | Dans Telegram : `/credit`, puis `15000`, puis `24` | Le bot affiche un récapitulatif et attend | « Rien n'est encore envoyé au microservice. » |
| 6 | Répondre `oui` | « ✅ Demande enregistrée. Référence : CRD-… » | « Après confirmation explicite, le bot appelle l'outil MCP `submitCreditRequest`. » |
| 7 | Navigateur A : *Mes demandes* | Les **deux** demandes, canaux Angular et Telegram | « Même microservice, même table, quel que soit le canal. » |
| 8 | Navigateur B : se connecter avec `conseiller1`, *Demandes de crédit* | Les deux demandes du client n° 1 | « Le conseiller voit toutes les demandes. » |
| 9 | Sur la demande Telegram : *Refuser*, laisser le motif vide, *Confirmer* | Message « Un motif est obligatoire… » | « Le motif est exigé pour un refus. » |
| 10 | Saisir « Revenus insuffisants », *Confirmer la décision* | Statut Refusée, date et conseiller affichés | « La décision est enregistrée et définitive. » |
| 11 | Navigateur B : *Tableau de bord* | En attente 1, Refusées 1, délai moyen renseigné | « Les deux canaux alimentent les mêmes indicateurs. » |
| 12 | Tableau de bord : choisir une période qui exclut aujourd'hui, *Filtrer*, puis *Toute la période* | Compteurs à 0, puis de nouveau 1 / 1 | « Le filtre porte sur la date de dépôt. » |
| 13 | Navigateur A (sans recharger) | Notification « Votre demande … a été refusée. Motif : … » ; statut Refusée dans *Mes demandes* | « Le client est informé dès que la décision est prise. » |

---

## 3. Montrer que l'API interdit

Dans l'interface, `client1` n'a aucun menu conseiller, et l'URL <http://localhost:4200/advisor/dashboard> affiche « Accès refusé ». Mais la vraie preuve est côté serveur :

```powershell
function Get-Token($user) {
  (Invoke-RestMethod http://localhost:8080/realms/ebank-realm/protocol/openid-connect/token -Method Post `
     -Body @{ grant_type='password'; client_id='ebank-angular'; username=$user; password='1234' }).access_token
}
$c1 = @{ Authorization = "Bearer $(Get-Token client1)" }
$c2 = @{ Authorization = "Bearer $(Get-Token client2)" }
$api = 'http://localhost:9999/CREDIT-SERVICE/api/credits'
$ref = 'CRD-XXXX'   # référence de la demande Telegram de client1
```

| Commande | Attendu | Ce que cela prouve |
|---|---|---|
| `Invoke-RestMethod "$api/mine/$ref" -Headers $c1` | 200 | Le propriétaire lit sa demande |
| `Invoke-RestMethod "$api/mine/$ref" -Headers $c2` | **403** | Un autre client ne peut pas la consulter |
| `Invoke-RestMethod "$api/stats" -Headers $c1` | **403** | Un client n'accède pas au tableau de bord |
| `Invoke-RestMethod "$api/$ref/decision" -Method Post -Headers $c1 -ContentType application/json -Body '{"decision":"ACCEPTEE"}'` | **403** | Un client ne peut pas prendre de décision |
| `Invoke-RestMethod "http://localhost:9999/ANALYTICS-SERVICE/api/analytics/summary" -Headers $c1` | **403** | Idem pour le tableau de bord temps réel |
| `Invoke-RestMethod "$api/mine"` | **401** | Sans jeton, rien ne passe |

Tout cela est rejoué automatiquement par :

```powershell
python docs/demo/credit-demo.py
```

Le script obtient des jetons Keycloak, dépose une demande par canal (le canal Telegram est simulé par un appel direct aux outils MCP, comme le fait le bot), vérifie les 403 / 400 / 409 et la notification unique. Il sert aussi de plan B si Telegram n'est pas disponible le jour de la démo.

---

## 4. Dépôt Telegram interrompu

1. Navigateur A : noter le nombre de demandes dans *Mes demandes*.
2. Telegram : `/credit`, `8000`, `12`, puis répondre `non` → « Demande annulée : aucune demande n'a été créée. »
3. Recommencer `/credit`, `8000`, `12` et **ne rien répondre**.
4. *Mes demandes* : le nombre n'a pas changé.

Preuve automatique, sans Telegram :

```powershell
mvn -pl ebank-bot -Dtest=CreditRequestFlowTest test
```

Le test `noMcpCallBeforeExplicitConfirmation` vérifie que l'outil MCP n'est jamais appelé avant la confirmation ni après une annulation.

---

## 5. Opérations en temps réel (Kafka + Kafka Streams)

1. Navigateur B (`conseiller1`) : *Opérations temps réel*. Le badge indique `Kafka Streams : RUNNING`.
2. Cliquer plusieurs fois sur *Opération aléatoire*, ou saisir un débit / crédit sur un compte.
3. En une à deux secondes, sans recharger : le nombre d'opérations, les débits et crédits cumulés, la ligne du compte et la fenêtre de temps en cours changent.
4. Attendre une minute et recommencer : une nouvelle ligne de période apparaît.

Pour montrer les événements eux-mêmes :

```powershell
docker exec -it ebank-kafka /opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server localhost:9092 --topic bank-operations --from-beginning
```

Phrase à dire : « Après chaque opération, ebank-service publie un événement ; analytics-service le consomme avec Kafka Streams et agrège par compte et par fenêtre de temps ; Angular interroge ces agrégats toutes les deux secondes. »

---

## 6. Extension : notifications

1. La notification de l'étape 13 est la première partie : le client est informé dès la décision.
2. Navigateur B : sur la demande traitée, cliquer deux fois sur *Rejouer l'événement*. Le même événement Kafka (`DECISION-CRD-…`) est republié.
3. Navigateur A : aucune nouvelle notification n'apparaît. Dans *Mes demandes*, la notification indique « événement reçu 3 fois, une seule notification affichée ».
4. Dans le terminal de `credit-service` : lignes `Duplicate event DECISION-CRD-… ignored`.

Phrase à dire : « L'identifiant de l'événement est unique en base ; un doublon incrémente seulement un compteur. »

---

## 7. Dépannage

| Symptôme | Cause / solution |
|---|---|
| Angular reste blanc ou boucle sur la connexion | Keycloak n'est pas démarré, ou le realm n'a pas été importé : `docker compose down -v` puis `docker compose up -d` |
| `Cannot find module 'keycloak-js'` | Lancer `npm install` dans `angular-front` |
| 401 sur tous les appels | Les services ne joignent pas Keycloak sur `localhost:8080`, ou l'horloge / le realm a changé : se reconnecter |
| 403 « Aucun client E-Bank n'est associé à ce compte » | L'attribut `customerId` manque sur l'utilisateur Keycloak ; pour `client1` et `client2`, une correspondance de secours existe dans `credit-service/application.yml` |
| 404 sur `/CREDIT-SERVICE/...` | Le service n'est pas encore enregistré dans Eureka : attendre quelques secondes |
| Badge `Kafka Streams` différent de `RUNNING` | Kafka n'est pas démarré (`docker ps`), ou analytics-service vient de démarrer : attendre |
| Les opérations s'enregistrent mais le tableau ne bouge pas | Vérifier le terminal d'`ebank-service` (événement non publié) et que Kafka écoute sur 9092 |
| Le bot répond « le service de crédit est momentanément indisponible » | `credit-service` n'était pas démarré quand le bot a démarré : redémarrer `ebank-bot` |
| « Code de liaison invalide ou expiré » | Le code vaut 10 minutes et ne sert qu'une fois : en générer un nouveau |
| Données d'une démo précédente | Redémarrer `credit-service` (H2 en mémoire) |
| Accents illisibles dans PowerShell | `[Console]::OutputEncoding = [Text.Encoding]::UTF8` |

---

## 8. Livrables

1. **Dépôt** : code, `docker-compose.yml`, `keycloak/ebank-realm.json`, fichiers de configuration de chaque service.
2. **README** : étapes de lancement, comptes de démonstration, scénarios à tester.
3. **Schéma d'architecture** : diagramme Mermaid en tête du README, avec les deux parcours de dépôt, le rôle de Keycloak et l'appel via MCP.
