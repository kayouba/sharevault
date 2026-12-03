import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { LinkService } from '../../../core/links/link.service';
import { LinkCreateForm } from './link-create-form';

describe('LinkCreateForm', () => {
  const links = { create: vi.fn() };
  let fixture: ComponentFixture<LinkCreateForm>;

  beforeEach(async () => {
    links.create.mockReset().mockReturnValue(of({ id: 'l1', token: 't' }));
    TestBed.configureTestingModule({
      imports: [LinkCreateForm],
      providers: [{ provide: LinkService, useValue: links }],
    });
    fixture = TestBed.createComponent(LinkCreateForm);
    fixture.componentRef.setInput('documentId', 'doc-1');
    await fixture.whenStable();
  });

  function type(name: string, value: string): void {
    const input = fixture.nativeElement.querySelector(`[formControlName=${name}]`) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  async function submit(): Promise<void> {
    (fixture.nativeElement.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  }

  function localDateTime(offsetMs: number): string {
    const date = new Date(Date.now() + offsetMs);
    return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
  }

  it('refuses an expiration date in the past', async () => {
    type('expiresAt', localDateTime(-3_600_000));

    await submit();

    expect(links.create).not.toHaveBeenCalled();
  });

  it('refuses a quota that is zero, negative or not an integer', async () => {
    for (const quota of ['0', '-2', '1.5']) {
      type('maxViews', quota);
      await submit();
    }

    expect(links.create).not.toHaveBeenCalled();
  });

  it('refuses a link password shorter than 8 characters', async () => {
    type('password', 'short');

    await submit();

    expect(links.create).not.toHaveBeenCalled();
  });

  it('creates an unconstrained link with explicit nulls', async () => {
    await submit();

    expect(links.create).toHaveBeenCalledWith('doc-1', { expiresAt: null, maxViews: null, password: null });
  });

  it('sends a future expiration as an ISO instant and a positive quota', async () => {
    const local = localDateTime(86_400_000);
    type('expiresAt', local);
    type('maxViews', '3');
    type('password', 'link-password');

    await submit();

    expect(links.create).toHaveBeenCalledWith('doc-1', {
      expiresAt: new Date(local).toISOString(),
      maxViews: 3,
      password: 'link-password',
    });
  });
});
