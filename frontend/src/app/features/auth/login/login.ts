import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthHero } from '../auth-hero';
import { AuthService } from '../../../core/auth/auth.service';
import { genericErrorMessage } from '../../../shared/http-error';

const DEFAULT_PAGE = '/documents';

/** N'accepte qu'un chemin interne à l'application ("/..." mais pas "//hote"). */
export function safeReturnUrl(returnUrl: string | null): string {
  return returnUrl?.startsWith('/') && !returnUrl.startsWith('//') ? returnUrl : DEFAULT_PAGE;
}

@Component({
  selector: 'app-login',
  imports: [AuthHero, MatIconModule, ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './login.html',
  styleUrl: '../auth.scss',
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly justRegistered = this.route.snapshot.queryParamMap.has('registered');

  submit(): void {
    if (this.form.invalid || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: () => {
        void this.router.navigateByUrl(safeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl')));
      },
      error: (error: unknown) => {
        this.pending.set(false);
        this.error.set(error instanceof HttpErrorResponse && error.status === 401
          ? 'Email ou mot de passe incorrect.'
          : genericErrorMessage(error));
      },
    });
  }
}
