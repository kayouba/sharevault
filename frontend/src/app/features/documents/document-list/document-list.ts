import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorIntl, MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { RouterLink } from '@angular/router';
import {
  ACCEPTED_CONTENT_TYPES,
  DocumentSummary,
  MAX_FILE_SIZE_BYTES,
  Page,
} from '../../../core/documents/document.models';
import { DocumentService } from '../../../core/documents/document.service';
import { FileKind, fileKind } from '../../../shared/file-kind';
import { FileSizePipe } from '../../../shared/file-size.pipe';
import { genericErrorMessage } from '../../../shared/http-error';
import { PaginatorIntlFr } from '../../../shared/paginator-intl-fr';

const EMPTY_PAGE: Page<DocumentSummary> = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

/** Renvoie la raison du refus, ou null si le fichier peut être envoyé au serveur. */
export function clientSideRejection(file: File): string | null {
  if (!ACCEPTED_CONTENT_TYPES.includes(file.type)) {
    return 'Type de fichier non autorisé (PDF, PNG, JPEG, TXT ou DOCX).';
  }
  if (file.size > MAX_FILE_SIZE_BYTES) {
    return 'Le fichier dépasse 10 Mo.';
  }
  if (file.size === 0) {
    return 'Le fichier est vide.';
  }
  return null;
}

@Component({
  selector: 'app-document-list',
  imports: [DatePipe, FileSizePipe, RouterLink, MatButtonModule, MatIconModule, MatPaginatorModule, MatProgressBarModule, MatTableModule],
  templateUrl: './document-list.html',
  styleUrl: './document-list.scss',
  providers: [{ provide: MatPaginatorIntl, useClass: PaginatorIntlFr }],
})
export class DocumentList implements OnInit {
  private readonly documents = inject(DocumentService);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly columns = ['originalFilename', 'sizeBytes', 'createdAt', 'actions'];
  protected readonly acceptAttribute = ACCEPTED_CONTENT_TYPES.join(',');
  protected readonly page = signal(EMPTY_PAGE);
  protected readonly loading = signal(false);
  protected readonly uploading = signal(false);
  protected kind(document: DocumentSummary): FileKind {
    return fileKind(document.contentType);
  }

  private pageIndex = 0;
  private pageSize = 10;

  ngOnInit(): void {
    this.load();
  }

  protected onPage(event: PageEvent): void {
    this.pageIndex = event.pageIndex;
    this.pageSize = event.pageSize;
    this.load();
  }

  protected onFileSelected(input: HTMLInputElement): void {
    const file = input.files?.item(0);
    input.value = '';
    if (!file) {
      return;
    }
    const rejection = clientSideRejection(file);
    if (rejection) {
      this.notify(rejection);
      return;
    }
    this.uploading.set(true);
    this.documents.upload(file).subscribe({
      next: (document) => {
        this.uploading.set(false);
        this.notify(`« ${document.originalFilename} » a été déposé.`);
        this.pageIndex = 0;
        this.load();
      },
      error: (error: unknown) => {
        this.uploading.set(false);
        this.notify(genericErrorMessage(error));
      },
    });
  }

  protected remove(document: DocumentSummary): void {
    const confirmed = window.confirm(
      `Supprimer « ${document.originalFilename} » ? Tous ses liens de partage actifs seront révoqués.`,
    );
    if (!confirmed) {
      return;
    }
    this.documents.delete(document.id).subscribe({
      next: () => {
        this.notify('Document supprimé.');
        this.load();
      },
      error: (error: unknown) => this.notify(genericErrorMessage(error)),
    });
  }

  private load(): void {
    this.loading.set(true);
    this.documents.list(this.pageIndex, this.pageSize).subscribe({
      next: (page) => {
        this.page.set(page);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.notify(genericErrorMessage(error));
      },
    });
  }

  private notify(message: string): void {
    this.snackBar.open(message, 'OK', { duration: 5000 });
  }
}
