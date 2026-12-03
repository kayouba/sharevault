import { Component, inject, signal } from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, ValidatorFn } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { ExtendLinkRequest, ShareLink } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { businessErrorMessage } from '../../../shared/http-error';

const WEEK_MS = 7 * 24 * 60 * 60 * 1000;
const EXTRA_VIEWS = 5;

/** Format attendu par un champ datetime-local, à l'heure locale du navigateur. */
export function toLocalInput(time: number): string {
  const date = new Date(time);
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/** Comme le serveur : la nouvelle date doit dépasser à la fois maintenant et l'expiration actuelle. */
function laterThan(current: string | null): ValidatorFn {
  return (control: AbstractControl<string>): ValidationErrors | null => {
    const floor = Math.max(Date.now(), current ? Date.parse(current) : 0);
    return Date.parse(control.value) > floor ? null : { notLater: true };
  };
}

function moreThan(current: number | null): ValidatorFn {
  return (control: AbstractControl<number | null>): ValidationErrors | null => {
    const value = control.value;
    return value !== null && Number.isInteger(value) && value > (current ?? 0) ? null : { notMore: true };
  };
}

@Component({
  selector: 'app-extend-link-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatIconModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Prolonger le lien</h2>
    <form [formGroup]="form" (ngSubmit)="submit()">
      <mat-dialog-content>
        <p class="hint">La même URL reste valable : le destinataire n'a rien à faire.</p>
        @if (link.expiresAt) {
          <mat-form-field appearance="outline">
            <mat-label>Nouvelle expiration</mat-label>
            <mat-icon matPrefix>event</mat-icon>
            <input matInput type="datetime-local" formControlName="expiresAt" />
            <mat-hint>Actuellement : {{ currentExpiry }}</mat-hint>
            <mat-error>Doit être après l'expiration actuelle et dans le futur</mat-error>
          </mat-form-field>
        }
        @if (link.maxViews !== null) {
          <mat-form-field appearance="outline">
            <mat-label>Nouveau quota de consultations</mat-label>
            <mat-icon matPrefix>visibility</mat-icon>
            <input matInput type="number" min="1" step="1" formControlName="maxViews" />
            <mat-hint>Actuellement : {{ link.viewCount }} / {{ link.maxViews }}</mat-hint>
            <mat-error>Doit dépasser {{ link.maxViews }}</mat-error>
          </mat-form-field>
        }
        @if (error()) {
          <p class="error" role="alert">{{ error() }}</p>
        }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button type="button" mat-dialog-close>Annuler</button>
        <button mat-flat-button type="submit" [disabled]="form.invalid || pending()">
          <mat-icon>more_time</mat-icon>Prolonger
        </button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-dialog-content { display: flex; flex-direction: column; gap: 12px; min-width: min(420px, 80vw); }
    .hint { margin: 0 0 4px; color: var(--sv-muted); }
    .error { color: var(--mat-sys-error); margin: 0; }
  `,
})
export class ExtendLinkDialog {
  private readonly links = inject(LinkService);
  private readonly dialogRef = inject<MatDialogRef<ExtendLinkDialog, ShareLink>>(MatDialogRef);
  protected readonly link = inject<ShareLink>(MAT_DIALOG_DATA);

  protected readonly currentExpiry = this.link.expiresAt ? new Date(this.link.expiresAt).toLocaleString('fr-FR') : '';
  protected readonly form = new FormGroup({
    expiresAt: new FormControl(this.defaultExpiry(), { nonNullable: true, validators: laterThan(this.link.expiresAt) }),
    maxViews: new FormControl<number | null>(
      this.link.maxViews === null ? null : this.link.maxViews + EXTRA_VIEWS,
      moreThan(this.link.maxViews),
    ),
  });
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    // Seuls les champs affichés comptent : un lien sans quota n'envoie pas de quota.
    if (!this.link.expiresAt) {
      this.form.controls.expiresAt.disable();
    }
    if (this.link.maxViews === null) {
      this.form.controls.maxViews.disable();
    }
  }

  submit(): void {
    if (this.form.invalid || this.pending()) {
      return;
    }
    const { expiresAt, maxViews } = this.form.value;
    const request: ExtendLinkRequest = {
      expiresAt: expiresAt ? new Date(expiresAt).toISOString() : null,
      maxViews: maxViews ?? null,
    };
    this.pending.set(true);
    this.error.set(null);
    this.links.extend(this.link.id, request).subscribe({
      next: (link) => this.dialogRef.close(link),
      error: (error: unknown) => {
        this.pending.set(false);
        this.error.set(businessErrorMessage(error));
      },
    });
  }

  private defaultExpiry(): string {
    if (!this.link.expiresAt) {
      return '';
    }
    return toLocalInput(Math.max(Date.now(), Date.parse(this.link.expiresAt)) + WEEK_MS);
  }
}
