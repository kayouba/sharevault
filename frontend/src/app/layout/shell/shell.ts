import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink, RouterOutlet } from '@angular/router';
import { catchError, of } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';

/** Initiales affichées dans l'avatar : « Camille Laurent » donne « CL ». */
export function initials(displayName: string): string {
  return displayName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');
}

@Component({
  selector: 'app-shell',
  imports: [RouterLink, RouterOutlet, MatButtonModule, MatIconModule, MatToolbarModule, MatTooltipModule],
  template: `
    <mat-toolbar class="toolbar">
      <a routerLink="/documents" class="brand">
        <span class="logo"><mat-icon>shield_lock</mat-icon></span>
        ShareVault
      </a>
      <span class="spacer"></span>
      @if (user(); as current) {
        <span class="user">
          <span class="avatar" aria-hidden="true">{{ avatar() }}</span>
          <span class="identity">
            <span class="name">{{ current.displayName }}</span>
            <span class="email">{{ current.email }}</span>
          </span>
        </span>
      }
      <button mat-icon-button type="button" (click)="logout()" aria-label="Se déconnecter" matTooltip="Se déconnecter">
        <mat-icon>logout</mat-icon>
      </button>
    </mat-toolbar>
    <main>
      <router-outlet />
    </main>
  `,
  styles: `
    .toolbar {
      position: sticky;
      top: 0;
      z-index: 10;
      gap: 12px;
      background: rgb(255 255 255 / 85%);
      backdrop-filter: blur(8px);
      border-bottom: 1px solid var(--sv-border);
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 10px;
      color: var(--sv-navy);
      text-decoration: none;
      font-weight: 700;
      font-size: 1.15rem;
    }
    .logo {
      display: grid;
      place-items: center;
      width: 34px;
      height: 34px;
      border-radius: 10px;
      color: #fff;
      background: linear-gradient(135deg, var(--sv-navy), var(--sv-blue));
    }
    .spacer { flex: 1; }
    .user { display: flex; align-items: center; gap: 10px; }
    .avatar {
      display: grid;
      place-items: center;
      width: 36px;
      height: 36px;
      border-radius: 50%;
      font-size: 0.85rem;
      font-weight: 600;
      color: var(--sv-navy);
      background: var(--sv-amber);
    }
    .identity { display: flex; flex-direction: column; line-height: 1.2; }
    .name { font-size: 0.9rem; font-weight: 600; }
    .email { font-size: 0.75rem; color: var(--sv-muted); }
    main { max-width: 1120px; margin: 0 auto; padding: 32px 16px 48px; }
    @media (max-width: 640px) {
      .identity { display: none; }
    }
  `,
})
export class Shell {
  private readonly auth = inject(AuthService);

  protected readonly user = toSignal(this.auth.me().pipe(catchError(() => of(null))), { initialValue: null });
  protected readonly avatar = computed(() => initials(this.user()?.displayName ?? ''));

  protected logout(): void {
    this.auth.logout();
  }
}
