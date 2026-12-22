import { computed, Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK_CONFIG, ROLE_CLIENT, ROLE_CONSEILLER } from '../app.settings';

/**
 * OpenID Connect login with Keycloak (authorization code flow + PKCE).
 * The access token obtained here is attached to every gateway call by the auth interceptor.
 */
@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private readonly keycloak = new Keycloak(KEYCLOAK_CONFIG);

  readonly authenticated = signal(false);
  readonly username = signal('');
  readonly fullName = signal('');
  readonly roles = signal<string[]>([]);

  readonly isClient = computed(() => this.roles().includes(ROLE_CLIENT));
  readonly isConseiller = computed(() => this.roles().includes(ROLE_CONSEILLER));

  /** Called once at application start-up: redirects to the Keycloak login page when needed. */
  async init(): Promise<void> {
    const authenticated = await this.keycloak.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false,
    });
    this.authenticated.set(authenticated);

    const token = this.keycloak.tokenParsed;
    if (token) {
      this.username.set(String(token['preferred_username'] ?? token.sub ?? ''));
      this.fullName.set(String(token['name'] ?? token['preferred_username'] ?? ''));
      this.roles.set(token.realm_access?.roles ?? []);
    }
  }

  hasRole(role: string): boolean {
    return this.roles().includes(role);
  }

  /** Returns a valid access token, refreshing it when it is about to expire. */
  async getToken(): Promise<string | undefined> {
    try {
      await this.keycloak.updateToken(30);
    } catch {
      await this.keycloak.login();
    }
    return this.keycloak.token;
  }

  logout(): void {
    void this.keycloak.logout({ redirectUri: window.location.origin });
  }
}
