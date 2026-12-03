import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AccessLogEntry } from '../../../core/links/link.models';
import { LinkService } from '../../../core/links/link.service';
import { LinkAccessLog } from './link-access-log';

const ENTRY: AccessLogEntry = {
  id: 1,
  occurredAt: '2026-11-30T12:00:00Z',
  outcome: 'BAD_PASSWORD',
  ipHash: 'a'.repeat(64),
  userAgent: 'Firefox',
  previousHash: '0'.repeat(64),
  entryHash: 'b'.repeat(64),
};

describe('LinkAccessLog', () => {
  const links = { accessLog: vi.fn(), verifyIntegrity: vi.fn() };
  let fixture: ComponentFixture<LinkAccessLog>;

  beforeEach(async () => {
    links.accessLog.mockReset().mockReturnValue(of([ENTRY]));
    TestBed.configureTestingModule({
      imports: [LinkAccessLog],
      providers: [{ provide: LinkService, useValue: links }],
    });
    fixture = TestBed.createComponent(LinkAccessLog);
    fixture.componentRef.setInput('linkId', 'l1');
    await fixture.whenStable();
  });

  function text(): string {
    return fixture.nativeElement.textContent as string;
  }

  async function verify(): Promise<void> {
    (fixture.nativeElement.querySelector('header button') as HTMLButtonElement).click();
    await fixture.whenStable();
  }

  it('lists attempts with a readable outcome and only a prefix of the hashed IP', () => {
    expect(links.accessLog).toHaveBeenCalledWith('l1');
    expect(text()).toContain('Refusé : mauvais mot de passe');
    expect(text()).toContain('aaaaaaaaaaaa…');
    expect(text()).not.toContain('a'.repeat(13));
  });

  it('reports a valid chain', async () => {
    links.verifyIntegrity.mockReturnValue(of({ valid: true, entriesChecked: 1, firstBrokenIndex: null }));

    await verify();

    expect(text()).toContain('Chaîne intègre');
  });

  it('reports the position of the first broken entry, counted from 1', async () => {
    links.verifyIntegrity.mockReturnValue(of({ valid: false, entriesChecked: 2, firstBrokenIndex: 2 }));

    await verify();

    expect(text()).toContain("Rupture détectée à l'entrée n°3");
  });

  it('reloads when another link is selected, and forgets the previous verdict', async () => {
    links.verifyIntegrity.mockReturnValue(of({ valid: true, entriesChecked: 1, firstBrokenIndex: null }));
    await verify();

    fixture.componentRef.setInput('linkId', 'l2');
    await fixture.whenStable();

    expect(links.accessLog).toHaveBeenLastCalledWith('l2');
    expect(text()).not.toContain('Chaîne intègre');
  });
});
