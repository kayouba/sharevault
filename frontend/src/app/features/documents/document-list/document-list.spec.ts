import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { DocumentSummary, MAX_FILE_SIZE_BYTES } from '../../../core/documents/document.models';
import { DocumentService } from '../../../core/documents/document.service';
import { DocumentList, clientSideRejection } from './document-list';

const REPORT: DocumentSummary = {
  id: 'doc-1',
  originalFilename: 'rapport.pdf',
  contentType: 'application/pdf',
  sizeBytes: 2048,
  checksumSha256: 'sha',
  createdAt: '2026-11-30T12:00:00Z',
};

describe('DocumentList', () => {
  const documents = { list: vi.fn(), upload: vi.fn(), delete: vi.fn() };
  let fixture: ComponentFixture<DocumentList>;

  beforeEach(async () => {
    documents.list.mockReset().mockReturnValue(
      of({ content: [REPORT], page: 0, size: 10, totalElements: 1, totalPages: 1 }),
    );
    documents.upload.mockReset();
    documents.delete.mockReset().mockReturnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [DocumentList],
      providers: [provideRouter([]), { provide: DocumentService, useValue: documents }],
    });
    fixture = TestBed.createComponent(DocumentList);
    await fixture.whenStable();
  });

  afterEach(() => vi.restoreAllMocks());

  function deleteButton(): HTMLButtonElement {
    return fixture.nativeElement.querySelector('td.actions button') as HTMLButtonElement;
  }

  it('lists the documents of the first page', () => {
    expect(documents.list).toHaveBeenCalledWith(0, 10);
    expect(fixture.nativeElement.textContent).toContain('rapport.pdf');
    expect(fixture.nativeElement.textContent).toContain('2 Ko');
  });

  it('deletes only after confirmation', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    deleteButton().click();

    expect(documents.delete).toHaveBeenCalledWith('doc-1');
  });

  it('does nothing when the deletion is cancelled', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);

    deleteButton().click();

    expect(documents.delete).not.toHaveBeenCalled();
  });

  it('rejects disallowed or oversized files before any upload', () => {
    const executable = new File(['MZ'], 'setup.exe', { type: 'application/x-msdownload' });
    const huge = new File([new Uint8Array(MAX_FILE_SIZE_BYTES + 1)], 'big.pdf', { type: 'application/pdf' });
    const valid = new File(['%PDF'], 'ok.pdf', { type: 'application/pdf' });

    expect(clientSideRejection(executable)).toContain('non autorisé');
    expect(clientSideRejection(huge)).toContain('10 Mo');
    expect(clientSideRejection(valid)).toBeNull();
  });
});
