/** Central place for the URLs used by the SPA. */
export const GATEWAY_URL = 'http://localhost:9999';

export const CREDIT_API = `${GATEWAY_URL}/CREDIT-SERVICE/api/credits`;
export const NOTIFICATION_API = `${GATEWAY_URL}/CREDIT-SERVICE/api/notifications`;
export const ANALYTICS_API = `${GATEWAY_URL}/ANALYTICS-SERVICE/api/analytics`;
export const EBANK_API = `${GATEWAY_URL}/EBANK-SERVICE`;

/** Keycloak realm started by docker compose (see keycloak/ebank-realm.json). */
export const KEYCLOAK_CONFIG = {
  url: 'http://localhost:8080',
  realm: 'ebank-realm',
  clientId: 'ebank-angular',
};

export const ROLE_CLIENT = 'CLIENT';
export const ROLE_CONSEILLER = 'CONSEILLER';
