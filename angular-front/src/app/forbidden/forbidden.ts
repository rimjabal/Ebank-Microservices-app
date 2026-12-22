import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="container py-5 text-center">
      <h3><i class="bi bi-shield-lock"></i> Accès refusé</h3>
      <p class="text-muted">Votre rôle ne donne pas accès à cette page.</p>
      <a class="btn btn-primary" routerLink="/">Retour à l'accueil</a>
    </div>
  `,
})
export class Forbidden {}
