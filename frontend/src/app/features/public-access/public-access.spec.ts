import { HttpErrorResponse, HttpHeaders, HttpResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { PublicLinkInfo, PublicLinkService } from '../../core/public/public-link.service';
import { PublicAccess } from './public-access';

const OPEN: PublicLinkInfo = { passwordRequired: false, filename: 'rapport.pdf', contentType: 'application/pdf', sizeBytes: 42 };
const PROTECTED: PublicLinkInfo = { passwordRequired: true, filename: null, contentType: null, sizeBytes: null };

function refusal(status: number): Observable<never> {
  return throwError(() => new HttpErrorResponse({ status }));
}

describe('PublicAccess', () => {
  const publicLinks = { preview: vi.fn(), download: vi.fn() };
  let fixture: ComponentFixture<PublicAccess>;

  async function render(preview: Observable<PublicLinkInfo>): Promise<void> {
    publicLinks.preview.mockReturnValue(preview);
    TestBed.configureTestingModule({
      imports: [PublicAccess],
      providers: [{ provide: PublicLinkService, useValue: publicLinks }],
    });
    fixture = TestBed.createComponent(PublicAccess);
    fixture.componentRef.setInput('token', 'tok');
    await fixture.whenStable();
  }

  function text(): string {
    return fixture.nativeElement.textContent as string;
  }

  async function submit(password?: string): Promise<void> {
    if (password !== undefined) {
      const input = fixture.nativeElement.querySelector('input[type=password]') as HTMLInputElement;
      input.value = password;
      input.dispatchEvent(new Event('input'));
    }
    (fixture.nativeElement.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  beforeEach(() => {
    publicLinks.download.mockReset();
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:test');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => undefined);
  });

  afterEach(() => vi.restoreAllMocks());

  it('shows the file of an open link and downloads it', async () => {
    publicLinks.download.mockReturnValue(of(new HttpResponse({ body: new Blob(['%PDF']), headers: new HttpHeaders() })));
    await render(of(OPEN));
    expect(text()).toContain('rapport.pdf');

    await submit();

    expect(publicLinks.download).toHaveBeenCalledWith('tok', null);
    expect(text()).toContain('Téléchargement lancé');
  });

  it('shows the same message for an unknown, revoked or expired link', async () => {
    await render(refusal(404));

    expect(text()).toContain("introuvable ou n'est plus valide");
  });

  it('asks for the password of a protected link without revealing the file', async () => {
    await render(of(PROTECTED));

    expect(fixture.nativeElement.querySelector('input[type=password]')).not.toBeNull();
    expect(text()).not.toContain('.pdf');
  });

  it('keeps the form and explains a wrong password', async () => {
    publicLinks.download.mockReturnValue(refusal(401));
    await render(of(PROTECTED));

    await submit('wrong');

    expect(publicLinks.download).toHaveBeenCalledWith('tok', 'wrong');
    expect(text()).toContain('Mot de passe incorrect');
    expect(fixture.nativeElement.querySelector('input[type=password]')).not.toBeNull();
  });

  it('explains when the quota is exhausted', async () => {
    publicLinks.download.mockReturnValue(refusal(410));
    await render(of(OPEN));

    await submit();

    expect(text()).toContain('nombre maximal de consultations');
  });
});
