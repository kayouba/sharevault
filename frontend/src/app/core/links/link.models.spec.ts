import { RESTORE_WINDOW_MS, ShareLink, canExtend, canRestore, linkStatus } from './link.models';

const NOW = Date.parse('2026-11-30T12:00:00Z');
const ACTIVE: ShareLink = {
  id: 'l1',
  documentId: 'd1',
  token: 't',
  expiresAt: null,
  maxViews: null,
  viewCount: 0,
  passwordProtected: false,
  revokedAt: null,
  createdAt: '2026-11-30T10:00:00Z',
  updatedAt: null,
};

describe('linkStatus', () => {
  it('reports an unconstrained link as active', () => {
    expect(linkStatus(ACTIVE, NOW)).toBe('Actif');
  });

  it('follows the server evaluation order: revocation before expiry before quota', () => {
    const everythingWrong = { ...ACTIVE, revokedAt: '2026-11-30T11:00:00Z', expiresAt: '2026-11-30T11:00:00Z', maxViews: 1, viewCount: 1 };
    expect(linkStatus(everythingWrong, NOW)).toBe('Révoqué');
    expect(linkStatus({ ...everythingWrong, revokedAt: null }, NOW)).toBe('Expiré');
    expect(linkStatus({ ...everythingWrong, revokedAt: null, expiresAt: null }, NOW)).toBe('Quota atteint');
  });

  it('treats a link expiring exactly now as expired, like the server', () => {
    expect(linkStatus({ ...ACTIVE, expiresAt: '2026-11-30T12:00:00Z' }, NOW)).toBe('Expiré');
  });
});

describe('canRestore', () => {
  it('allows undoing a revocation during the server window only', () => {
    const revoked = { ...ACTIVE, revokedAt: new Date(NOW - RESTORE_WINDOW_MS + 1000).toISOString() };
    expect(canRestore(revoked, NOW)).toBe(true);
    expect(canRestore({ ...revoked, revokedAt: new Date(NOW - RESTORE_WINDOW_MS).toISOString() }, NOW)).toBe(false);
    expect(canRestore(ACTIVE, NOW)).toBe(false);
  });
});

describe('canExtend', () => {
  it('needs a limit to push back and a link that is not revoked', () => {
    expect(canExtend(ACTIVE)).toBe(false);
    expect(canExtend({ ...ACTIVE, maxViews: 3 })).toBe(true);
    expect(canExtend({ ...ACTIVE, expiresAt: '2026-11-30T11:00:00Z' })).toBe(true);
    expect(canExtend({ ...ACTIVE, maxViews: 3, revokedAt: '2026-11-30T11:00:00Z' })).toBe(false);
  });
});
