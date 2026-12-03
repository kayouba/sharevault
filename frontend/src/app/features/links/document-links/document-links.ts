import { Clipboard } from '@angular/cdk/clipboard';
import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import { DocumentSummary } from '../../../core/documents/document.models';
import { DocumentService } from '../../../core/documents/document.service';
import { LinkStatus, ShareLink, canExtend, canRestore, linkStatus, shareUrl } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { FileKind, fileKind } from '../../../shared/file-kind';
import { FileSizePipe } from '../../../shared/file-size.pipe';
import { businessErrorMessage, genericErrorMessage } from '../../../shared/http-error';
import { ExtendLinkDialog } from '../extend-link-dialog/extend-link-dialog';
import { LinkAccessLog } from '../link-access-log/link-access-log';
import { LinkCreateForm } from '../link-create-form/link-create-form';

const STATUS_TONES: Record<LinkStatus, 'success' | 'warning' | 'danger' | 'neutral'> = {
  Actif: 'success',
  'Quota atteint': 'warning',
  Révoqué: 'danger',
  Expiré: 'neutral',
};

@Component({
  selector: 'app-document-links',
  imports: [
    DatePipe,
    FileSizePipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressBarModule,
    MatTableModule,
    LinkAccessLog,
    LinkCreateForm,
  ],
  templateUrl: './document-links.html',
  styleUrl: './document-links.scss',
})
export class DocumentLinks implements OnInit {
  private readonly documents = inject(DocumentService);
  private readonly links = inject(LinkService);
  private readonly clipboard = inject(Clipboard);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);

  readonly id = input.required<string>();

  protected readonly document = signal<DocumentSummary | null>(null);
  protected readonly shareLinks = signal<ShareLink[]>([]);
  protected readonly columns = ['createdAt', 'status', 'views', 'protection', 'actions'];
  protected readonly status = linkStatus;
  protected readonly canExtend = canExtend;
  protected readonly canRestore = canRestore;
  protected readonly selectedLinkId = signal<string | null>(null);
  protected readonly activeCount = computed(() => this.shareLinks().filter((link) => linkStatus(link) === 'Actif').length);
  protected readonly totalViews = computed(() => this.shareLinks().reduce((sum, link) => sum + link.viewCount, 0));

  ngOnInit(): void {
    this.documents.get(this.id()).subscribe({
      next: (document) => this.document.set(document),
      error: (error: unknown) => this.notify(genericErrorMessage(error)),
    });
    this.loadLinks();
  }

  protected kind(document: DocumentSummary): FileKind {
    return fileKind(document.contentType);
  }

  protected tone(link: ShareLink): 'success' | 'warning' | 'danger' | 'neutral' {
    return STATUS_TONES[linkStatus(link)];
  }

  protected onCreated(link: ShareLink): void {
    this.clipboard.copy(shareUrl(link.token));
    this.notify('Lien créé et copié dans le presse-papiers.');
    this.loadLinks();
  }

  protected toggleLog(link: ShareLink): void {
    this.selectedLinkId.update((current) => (current === link.id ? null : link.id));
  }

  protected copy(link: ShareLink): void {
    this.clipboard.copy(shareUrl(link.token));
    this.notify('Lien copié dans le presse-papiers.');
  }

  protected revoke(link: ShareLink): void {
    if (!window.confirm('Révoquer ce lien ? Il deviendra immédiatement inutilisable.')) {
      return;
    }
    this.links.revoke(link.id).subscribe({
      next: () => {
        this.loadLinks();
        this.snackBar
          .open('Lien révoqué. Vous avez 10 minutes pour annuler.', 'Annuler', { duration: 10000 })
          .onAction()
          .subscribe(() => this.restore(link));
      },
      error: (error: unknown) => this.notify(genericErrorMessage(error)),
    });
  }

  protected restore(link: ShareLink): void {
    this.links.restore(link.id).subscribe({
      next: () => {
        this.notify('Révocation annulée : le lien fonctionne à nouveau.');
        this.loadLinks();
      },
      error: (error: unknown) => {
        this.notify(businessErrorMessage(error));
        this.loadLinks();
      },
    });
  }

  protected extend(link: ShareLink): void {
    this.dialog
      .open<ExtendLinkDialog, ShareLink, ShareLink>(ExtendLinkDialog, { data: link })
      .afterClosed()
      .subscribe((updated) => {
        if (updated) {
          this.notify('Lien prolongé : la même URL reste valable.');
          this.loadLinks();
        }
      });
  }

  private loadLinks(): void {
    this.links.listForDocument(this.id()).subscribe({
      next: (links) => this.shareLinks.set(links),
      error: (error: unknown) => this.notify(genericErrorMessage(error)),
    });
  }

  private notify(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 5000 });
  }
}
