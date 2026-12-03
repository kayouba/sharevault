import { Component } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

/** Panneau de présentation partagé par la connexion et l'inscription. */
@Component({
  selector: 'app-auth-hero',
  imports: [MatIconModule],
  template: `
    <div class="brand">
      <span class="logo"><mat-icon>shield_lock</mat-icon></span>
      ShareVault
    </div>
    <h2>Partagez vos documents. Gardez le contrôle.</h2>
    <ul>
      <li>
        <mat-icon>schedule</mat-icon>
        <span><strong>Liens éphémères</strong> : date d'expiration et nombre de consultations limité.</span>
      </li>
      <li>
        <mat-icon>key</mat-icon>
        <span><strong>Protection par mot de passe</strong> et révocation immédiate.</span>
      </li>
      <li>
        <mat-icon>verified</mat-icon>
        <span><strong>Journal d'accès chaîné</strong> : chaque consultation est tracée et vérifiable.</span>
      </li>
    </ul>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      justify-content: center;
      gap: 24px;
      padding: 48px;
      color: #fff;
      background:
        radial-gradient(circle at 85% 15%, rgb(79 179 217 / 35%), transparent 45%),
        linear-gradient(160deg, var(--sv-navy), var(--sv-blue));
    }
    .brand { display: flex; align-items: center; gap: 10px; font-size: 1.25rem; font-weight: 700; }
    .logo {
      display: grid;
      place-items: center;
      width: 40px;
      height: 40px;
      border-radius: 12px;
      color: var(--sv-navy);
      background: var(--sv-amber);
    }
    h2 { margin: 0; font-size: 2rem; line-height: 1.2; font-weight: 700; max-width: 14em; }
    ul { list-style: none; margin: 0; padding: 0; display: grid; gap: 16px; }
    li { display: flex; gap: 12px; align-items: flex-start; opacity: 0.92; line-height: 1.5; }
    li .mat-icon { flex: none; color: var(--sv-amber); }
  `,
})
export class AuthHero {}
