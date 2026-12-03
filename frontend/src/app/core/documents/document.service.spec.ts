import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { DocumentService } from './document.service';

describe('DocumentService', () => {
  let service: DocumentService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(DocumentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('requests the given page', () => {
    service.list(2, 20).subscribe();

    const request = http.expectOne((r) => r.url === '/api/documents');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('20');
  });

  it('uploads the file as multipart under the "file" part', () => {
    const file = new File(['%PDF-1.7'], 'rapport.pdf', { type: 'application/pdf' });

    service.upload(file).subscribe();

    const body = http.expectOne('/api/documents').request.body as FormData;
    expect((body.get('file') as File).name).toBe('rapport.pdf');
  });

  it('encodes the identifier when deleting', () => {
    service.delete('a/b').subscribe();

    expect(http.expectOne('/api/documents/a%2Fb').request.method).toBe('DELETE');
  });
});
