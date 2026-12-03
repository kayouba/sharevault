import { Component, inject, input, output, signal } from '@angular/core';
import {
  AbstractControl,
  FormControl,
  FormGroup,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { CreateLinkRequest, ShareLink } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { genericErrorMessage } from '../../../shared/http-error';

/** Le serveur revérifie avec son horloge : ce contrôle évite seulement un aller-retour inutile. */
export function futureDate(control: AbstractControl<string>): ValidationErrors | null {
  return !control.value || Date.parse(control.value) > Date.now() ? null : { past: true };
}

export function positiveInteger(control: AbstractControl<number | null>): ValidationErrors | null {
  const value = control.value;
  return value === null || (Number.isInteger(value) && value >= 1) ? null : { positiveInteger: true };
}

@Component({
  selector: 'app-link-create-form',
  imports: [ReactiveFormsModule, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule],
  templateUrl: './link-create-form.html',
  styles: `
    .link-form { display: flex; flex-wrap: wrap; gap: 12px; align-items: flex-start; }
    mat-form-field { flex: 1 1 200px; }
    button { height: 56px; }
    .error { color: var(--mat-sys-error); width: 100%; margin: 0; }
  `,
})
export class LinkCreateForm {
  private readonly links = inject(LinkService);

  readonly documentId = input.required<string>();
  readonly created = output<ShareLink>();

  protected readonly form = new FormGroup({
    expiresAt: new FormControl('', { nonNullable: true, validators: futureDate }),
    maxViews: new FormControl<number | null>(null, positiveInteger),
    password: new FormControl('', { nonNullable: true, validators: [Validators.minLength(8), Validators.maxLength(72)] }),
  });
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  submit(): void {
    if (this.form.invalid || this.pending()) {
      return;
    }
    const { expiresAt, maxViews, password } = this.form.getRawValue();
    const request: CreateLinkRequest = {
      expiresAt: expiresAt ? new Date(expiresAt).toISOString() : null,
      maxViews,
      password: password || null,
    };
    this.pending.set(true);
    this.error.set(null);
    this.links.create(this.documentId(), request).subscribe({
      next: (link) => {
        this.pending.set(false);
        this.form.reset();
        this.created.emit(link);
      },
      error: (error: unknown) => {
        this.pending.set(false);
        this.error.set(genericErrorMessage(error));
      },
    });
  }
}
