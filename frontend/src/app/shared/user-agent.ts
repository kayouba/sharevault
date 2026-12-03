// L'ordre compte : Edge contient "Chrome", et Chrome contient "Safari".
const BROWSERS: [RegExp, string][] = [
  [/Edg\//, 'Edge'],
  [/Firefox\//, 'Firefox'],
  [/Chrome\//, 'Chrome'],
  [/Safari\//, 'Safari'],
];

// iOS avant macOS : un iPhone annonce aussi "like Mac OS X".
const SYSTEMS: [RegExp, string][] = [
  [/iPhone|iPad/, 'iOS'],
  [/Android/, 'Android'],
  [/Windows/, 'Windows'],
  [/Mac OS X/, 'macOS'],
  [/Linux/, 'Linux'],
];

/** Résumé lisible d'un User-Agent pour le journal ; la valeur complète reste disponible en infobulle. */
export function describeAgent(userAgent: string | null): string {
  if (!userAgent) {
    return 'Inconnu';
  }
  const browser = BROWSERS.find(([pattern]) => pattern.test(userAgent))?.[1];
  const system = SYSTEMS.find(([pattern]) => pattern.test(userAgent))?.[1];
  if (!browser) {
    return 'Autre';
  }
  return system ? `${browser} · ${system}` : browser;
}
