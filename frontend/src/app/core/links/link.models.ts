export interface ShareLink {
  id: string;
  documentId: string;
  token: string;
  expiresAt: string | null;
  maxViews: number | null;
  viewCount: number;
  passwordProtected: boolean;
  revokedAt: string | null;
  createdAt: string;
  updatedAt: string | null;
}

export type AccessOutcome = 'GRANTED' | 'EXPIRED' | 'QUOTA_EXCEEDED' | 'REVOKED' | 'BAD_PASSWORD' | 'NOT_FOUND';

export const OUTCOME_LABELS: Record<AccessOutcome, string> = {
  GRANTED: 'Accordé',
  EXPIRED: 'Refusé : expiré',
  QUOTA_EXCEEDED: 'Refusé : quota atteint',
  REVOKED: 'Refusé : révoqué',
  BAD_PASSWORD: 'Refusé : mauvais mot de passe',
  NOT_FOUND: 'Refusé : introuvable',
};

export interface AccessLogEntry {
  id: number;
  occurredAt: string;
  outcome: AccessOutcome;
  ipHash: string;
  userAgent: string | null;
  previousHash: string;
  entryHash: string;
}

export interface IntegrityReport {
  valid: boolean;
  entriesChecked: number;
  firstBrokenIndex: number | null;
}

export interface CreateLinkRequest {
  expiresAt: string | null;
  maxViews: number | null;
  password: string | null;
}

/** Champs nuls : valeur inchangée. */
export interface ExtendLinkRequest {
  expiresAt: string | null;
  maxViews: number | null;
}

/** Même délai que le serveur (ShareLinkService.RESTORE_WINDOW), qui reste seul juge. */
export const RESTORE_WINDOW_MS = 10 * 60 * 1000;

export function canRestore(link: ShareLink, now: number = Date.now()): boolean {
  return link.revokedAt !== null && now < Date.parse(link.revokedAt) + RESTORE_WINDOW_MS;
}

/** Un lien sans expiration ni quota n'a rien à prolonger. */
export function canExtend(link: ShareLink): boolean {
  return link.revokedAt === null && (link.expiresAt !== null || link.maxViews !== null);
}

export type LinkStatus = 'Actif' | 'Révoqué' | 'Expiré' | 'Quota atteint';

/** Même ordre de priorité que l'évaluation côté serveur. */
export function linkStatus(link: ShareLink, now: number = Date.now()): LinkStatus {
  if (link.revokedAt !== null) {
    return 'Révoqué';
  }
  if (link.expiresAt !== null && Date.parse(link.expiresAt) <= now) {
    return 'Expiré';
  }
  if (link.maxViews !== null && link.viewCount >= link.maxViews) {
    return 'Quota atteint';
  }
  return 'Actif';
}

export function shareUrl(token: string): string {
  return `${window.location.origin}/s/${token}`;
}
