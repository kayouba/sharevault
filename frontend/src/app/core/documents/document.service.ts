import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DocumentSummary, Page } from './document.models';

@Injectable({ providedIn: 'root' })
export class DocumentService {
  private readonly http = inject(HttpClient);

  list(page: number, size: number): Observable<Page<DocumentSummary>> {
    return this.http.get<Page<DocumentSummary>>('/api/documents', { params: { page, size } });
  }

  get(id: string): Observable<DocumentSummary> {
    return this.http.get<DocumentSummary>(`/api/documents/${encodeURIComponent(id)}`);
  }

  upload(file: File): Observable<DocumentSummary> {
    const body = new FormData();
    body.append('file', file, file.name);
    return this.http.post<DocumentSummary>('/api/documents', body);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/documents/${encodeURIComponent(id)}`);
  }
}
