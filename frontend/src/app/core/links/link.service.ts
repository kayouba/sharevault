import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AccessLogEntry, CreateLinkRequest, ExtendLinkRequest, IntegrityReport, ShareLink } from './link.models';

@Injectable({ providedIn: 'root' })
export class LinkService {
  private readonly http = inject(HttpClient);

  listForDocument(documentId: string): Observable<ShareLink[]> {
    return this.http.get<ShareLink[]>(`/api/documents/${encodeURIComponent(documentId)}/links`);
  }

  create(documentId: string, request: CreateLinkRequest): Observable<ShareLink> {
    return this.http.post<ShareLink>(`/api/documents/${encodeURIComponent(documentId)}/links`, request);
  }

  revoke(linkId: string): Observable<ShareLink> {
    return this.http.patch<ShareLink>(`/api/links/${encodeURIComponent(linkId)}/revoke`, null);
  }

  extend(linkId: string, request: ExtendLinkRequest): Observable<ShareLink> {
    return this.http.patch<ShareLink>(`/api/links/${encodeURIComponent(linkId)}/extend`, request);
  }

  restore(linkId: string): Observable<ShareLink> {
    return this.http.patch<ShareLink>(`/api/links/${encodeURIComponent(linkId)}/restore`, null);
  }

  accessLog(linkId: string): Observable<AccessLogEntry[]> {
    return this.http.get<AccessLogEntry[]>(`/api/links/${encodeURIComponent(linkId)}/access-log`);
  }

  verifyIntegrity(linkId: string): Observable<IntegrityReport> {
    return this.http.get<IntegrityReport>(`/api/links/${encodeURIComponent(linkId)}/audit-integrity`);
  }
}
