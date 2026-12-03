import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { DocumentService } from '../../../core/documents/document.service';
import { ShareLink } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { DocumentLinks } from './document-links';

const ACTIVE: ShareLink = {
  id: 'l1',
  documentId: 'doc-1',
  token: 'tok',
  expiresAt: null,
  maxViews: 2,
  viewCount: 1,
  passwordProtected: true,
  revokedAt: null,
  createdAt: '2026-11-30T10:00:00Z',
  updatedAt: null,
};

describe('DocumentLinks', () => {
  const links = { listForDocument: vi.fn(), revoke: vi.fn(), create: vi.fn() };
  const documents = { get: vi.fn() };
  let fixture: ComponentFixture<DocumentLinks>;

  beforeEach(async () => {
    links.listForDocument.mockReset().mockReturnValue(of([ACTIVE, { ...ACTIVE, id: 'l2', revokedAt: '2026-11-30T11:00:00Z' }]));
    links.revoke.mockReset().mockReturnValue(of(ACTIVE));
    documents.get.mockReturnValue(of({ id: 'doc-1', originalFilename: 'rapport.pdf' }));
    TestBed.configureTestingModule({
      imports: [DocumentLinks],
      providers: [
        provideRouter([]),
        { provide: LinkService, useValue: links },
        { provide: DocumentService, useValue: documents },
      ],
    });
    fixture = TestBed.createComponent(DocumentLinks);
    fixture.componentRef.setInput('id', 'doc-1');
    await fixture.whenStable();
  });

  afterEach(() => vi.restoreAllMocks());

  function revokeButtons(): HTMLButtonElement[] {
    return Array.from(fixture.nativeElement.querySelectorAll('td.actions button') as NodeListOf<HTMLButtonElement>)
      .filter((button) => button.textContent?.includes('Révoquer'));
  }

  it('shows each link with its status and view count', () => {
    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('rapport.pdf');
    expect(text).toContain('1 / 2');
    expect(text).toContain('Révoqué');
  });

  it('offers revocation only on active links', () => {
    expect(revokeButtons()).toHaveLength(1);
  });

  it('revokes after confirmation and refreshes the list', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);

    revokeButtons()[0].click();

    expect(links.revoke).toHaveBeenCalledWith('l1');
    expect(links.listForDocument).toHaveBeenCalledTimes(2);
  });

  it('does not revoke when cancelled', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);

    revokeButtons()[0].click();

    expect(links.revoke).not.toHaveBeenCalled();
  });
});
