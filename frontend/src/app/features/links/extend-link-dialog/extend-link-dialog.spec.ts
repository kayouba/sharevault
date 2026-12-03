import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { of } from 'rxjs';
import { ShareLink } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { ExtendLinkDialog, toLocalInput } from './extend-link-dialog';

const LINK: ShareLink = {
  id: 'l1',
  documentId: 'd1',
  token: 't',
  expiresAt: null,
  maxViews: 3,
  viewCount: 3,
  passwordProtected: false,
  revokedAt: null,
  createdAt: '2026-11-30T10:00:00Z',
  updatedAt: null,
};

describe('ExtendLinkDialog', () => {
  const links = { extend: vi.fn() };
  const dialogRef = { close: vi.fn() };

  function open(link: ShareLink) {
    TestBed.configureTestingModule({
      imports: [ExtendLinkDialog],
      providers: [
        { provide: LinkService, useValue: links },
        { provide: MatDialogRef, useValue: dialogRef },
        { provide: MAT_DIALOG_DATA, useValue: link },
      ],
    });
    const fixture = TestBed.createComponent(ExtendLinkDialog);
    fixture.detectChanges();
    return fixture;
  }

  beforeEach(() => vi.resetAllMocks());

  it('propose un quota plus élevé et n\'envoie que les champs du lien', () => {
    const updated = { ...LINK, maxViews: 8 };
    links.extend.mockReturnValue(of(updated));
    const fixture = open(LINK);

    expect(fixture.nativeElement.querySelector('input[type=datetime-local]')).toBeNull();
    fixture.componentInstance.submit();

    expect(links.extend).toHaveBeenCalledWith('l1', { expiresAt: null, maxViews: 8 });
    expect(dialogRef.close).toHaveBeenCalledWith(updated);
  });

  it('refuse un quota qui ne dépasse pas le quota actuel', () => {
    const fixture = open(LINK);
    const input = fixture.nativeElement.querySelector('input[type=number]') as HTMLInputElement;
    input.value = '3';
    input.dispatchEvent(new Event('input'));

    fixture.componentInstance.submit();

    expect(links.extend).not.toHaveBeenCalled();
  });

  it('formate une date pour un champ datetime-local', () => {
    expect(toLocalInput(new Date(2027, 0, 5, 9, 7).getTime())).toBe('2027-01-05T09:07');
  });
});
