import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, map, tap } from 'rxjs';
import { RegisterRequest, TokenResponse, User } from './auth.models';

interface StoredSession {
  token: string;
  expiresAt: number;
}

export const SESSION_STORAGE_KEY = 'sharevault.session';

/**
 * Détient le JWT de la session. Stockage en sessionStorage : le token disparaît à la fermeture de l'onglet.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<StoredSession | null>(readStoredSession());

  readonly isLoggedIn = computed(() => this.session() !== null);

  register(request: RegisterRequest): Observable<User> {
    return this.http.post<User>('/api/auth/register', request);
  }

  login(email: string, password: string): Observable<void> {
    return this.http.post<TokenResponse>('/api/auth/login', { email, password }).pipe(
      tap((response) => this.store({ token: response.accessToken, expiresAt: Date.parse(response.expiresAt) })),
      map(() => undefined),
    );
  }

  me(): Observable<User> {
    return this.http.get<User>('/api/auth/me');
  }

  /** Renvoie le token seulement s'il n'est pas expiré ; un token expiré est oublié. */
  token(): string | null {
    const current = this.session();
    if (current === null) {
      return null;
    }
    if (current.expiresAt <= Date.now()) {
      this.clear();
      return null;
    }
    return current.token;
  }

  isAuthenticated(): boolean {
    return this.token() !== null;
  }

  logout(): void {
    this.clear();
    void this.router.navigate(['/login']);
  }

  private store(session: StoredSession): void {
    sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
    this.session.set(session);
  }

  private clear(): void {
    sessionStorage.removeItem(SESSION_STORAGE_KEY);
    this.session.set(null);
  }
}

function readStoredSession(): StoredSession | null {
  try {
    const raw = sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (raw === null) {
      return null;
    }
    const parsed = JSON.parse(raw) as Partial<StoredSession>;
    return typeof parsed.token === 'string' && typeof parsed.expiresAt === 'number'
      ? { token: parsed.token, expiresAt: parsed.expiresAt }
      : null;
  } catch {
    return null;
  }
}
