import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { PublicLinkInfo, PublicLinkService } from '../../core/public/public-link.service';
import { fileKind } from '../../shared/file-kind';
import { FileSizePipe } from '../../shared/file-size.pipe';
import { genericErrorMessage } from '../../shared/http-error';
import { filenameFromDisposition, saveFile } from '../../shared/save-file';

type PublicState = 'loading' | 'ready' | 'password' | 'unavailable' | 'exhausted' | 'downloaded' | 'error';

@Component({
  selector: 'app-public-access',
  imports: [
    FileSizePipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
  ],
  templateUrl: './public-access.html',
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 24px;
      min-height: 100vh;
      padding: 48px 16px;
      box-sizing: border-box;
      background:
        radial-gradient(circle at 80% 0%, rgb(79 179 217 / 25%), transparent 40%),
        linear-gradient(180deg, #eaf1fb, #f5f7fb 60%);
    }
    .brand { display: flex; align-items: center; gap: 10px; font-weight: 700; font-size: 1.2rem; color: var(--sv-navy); }
    .logo {
      display: grid;
      place-items: center;
      width: 36px;
      height: 36px;
      border-radius: 10px;
      color: #fff;
      background: linear-gradient(135deg, var(--sv-navy), var(--sv-blue));
    }
    .public-card { width: 100%; max-width: 460px; padding: 32px; box-sizing: border-box; }
    .eyebrow { margin: 0 0 16px; font-size: 0.8rem; font-weight: 600; text-transform: uppercase; color: var(--sv-muted); }
    .file { display: flex; align-items: center; gap: 14px; }
    .file .file-icon { width: 56px; height: 56px; border-radius: 14px; }
    .name { margin: 0; font-weight: 600; font-size: 1.05rem; overflow-wrap: anywhere; }
    .meta { margin: 2px 0 0; color: var(--sv-muted); }
    form { display: flex; flex-direction: column; gap: 8px; margin-top: 24px; }
    button[type='submit'] { height: 48px; }
    .status { display: flex; flex-direction: column; align-items: center; gap: 8px; text-align: center; }
    .status h1 { margin: 8px 0 0; font-size: 1.3rem; }
    .status p { margin: 0; color: var(--sv-muted); }
    .status-icon { display: grid; place-items: center; width: 64px; height: 64px; border-radius: 50%; }
    .status-icon .mat-icon { font-size: 32px; width: 32px; height: 32px; }
    .success { background: #e3f6ec; color: #11683d; }
    .warning { background: #fff2dc; color: #8a5200; }
    .danger { background: #fde8e8; color: #a32020; }
    .neutral { background: #eceff3; color: #475467; }
    .error { color: var(--mat-sys-error); margin: 0; }
    .footer { display: flex; align-items: center; gap: 6px; margin: 0; font-size: 0.85rem; color: var(--sv-muted); }
    .footer .mat-icon { font-size: 18px; width: 18px; height: 18px; }
  `,
})
export class PublicAccess implements OnInit {
  private readonly publicLinks = inject(PublicLinkService);

  readonly token = input.required<string>();

  protected readonly state = signal<PublicState>('loading');
  protected readonly info = signal<PublicLinkInfo | null>(null);
  protected readonly kind = computed(() => fileKind(this.info()?.contentType ?? ''));
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly form = new FormGroup({ password: new FormControl('', { nonNullable: true }) });

  ngOnInit(): void {
    this.publicLinks.preview(this.token()).subscribe({
      next: (info) => {
        this.info.set(info);
        this.state.set(info.passwordRequired ? 'password' : 'ready');
      },
      error: (error: unknown) => this.handleRefusal(error),
    });
  }

  protected download(): void {
    if (this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    this.publicLinks.download(this.token(), this.form.controls.password.value || null).subscribe({
      next: (response) => {
        this.pending.set(false);
        const filename = filenameFromDisposition(response.headers.get('Content-Disposition'));
        saveFile(response.body ?? new Blob(), filename ?? this.info()?.filename ?? 'document');
        this.state.set('downloaded');
      },
      error: (error: unknown) => {
        this.pending.set(false);
        this.handleRefusal(error);
      },
    });
  }

  private handleRefusal(error: unknown): void {
    const status = error instanceof HttpErrorResponse ? error.status : null;
    if (status === 404) {
      this.state.set('unavailable');
    } else if (status === 410) {
      this.state.set('exhausted');
    } else if (status === 401) {
      this.error.set('Mot de passe incorrect.');
    } else {
      this.error.set(genericErrorMessage(error));
      if (this.state() === 'loading') {
        this.state.set('error');
      }
    }
  }
}
