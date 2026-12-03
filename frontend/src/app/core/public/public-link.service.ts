import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

export interface PublicLinkInfo {
  passwordRequired: boolean;
  filename: string | null;
  contentType: string | null;
  sizeBytes: number | null;
}

/** Accès anonyme : l'interceptor n'ajoute jamais le JWT sur ces URL. */
@Injectable({ providedIn: 'root' })
export class PublicLinkService {
  private readonly http = inject(HttpClient);

  preview(token: string): Observable<PublicLinkInfo> {
    return this.http.get<PublicLinkInfo>(`/api/public/${encodeURIComponent(token)}`);
  }

  download(token: string, password: string | null): Observable<HttpResponse<Blob>> {
    const body = password ? { password } : {};
    return this.http.post(`/api/public/${encodeURIComponent(token)}/download`, body, {
      responseType: 'blob',
      observe: 'response',
    });
  }
}
