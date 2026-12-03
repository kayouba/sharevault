import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';
import { AuthHero } from '../auth-hero';
import { AuthService } from '../../../core/auth/auth.service';
import { genericErrorMessage } from '../../../shared/http-error';

function passwordsMatch(group: AbstractControl): ValidationErrors | null {
  return group.get('password')?.value === group.get('confirmation')?.value ? null : { mismatch: true };
}

@Component({
  selector: 'app-register',
  imports: [AuthHero, MatIconModule, ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './register.html',
  styleUrl: '../auth.scss',
})
export class Register {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
      displayName: ['', [Validators.required, Validators.maxLength(120)]],
      password: ['', [Validators.required, Validators.minLength(12), Validators.maxLength(72)]],
      confirmation: ['', Validators.required],
    },
    { validators: passwordsMatch },
  );
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  submit(): void {
    if (this.form.invalid || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    const { email, displayName, password } = this.form.getRawValue();
    this.auth.register({ email, displayName, password }).subscribe({
      next: () => void this.router.navigate(['/login'], { queryParams: { registered: 1 } }),
      error: (error: unknown) => {
        this.pending.set(false);
        this.error.set(error instanceof HttpErrorResponse && error.status === 409
          ? 'Cette adresse email est déjà utilisée.'
          : genericErrorMessage(error));
      },
    });
  }
}
