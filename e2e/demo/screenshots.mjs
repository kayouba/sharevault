// Captures d'écran du README, prises sur une instance remplie par seed-demo.mjs.
// Usage : DEMO_PASSWORD='...' node demo/screenshots.mjs [URL]   (URL par défaut : http://127.0.0.1:8080)
import { chromium } from '@playwright/test';
import { mkdirSync } from 'node:fs';

const BASE = (process.argv[2] ?? 'http://127.0.0.1:8080').replace(/\/$/, '');
const PASSWORD = process.env.DEMO_PASSWORD;
const OUT = new URL('../../docs/screenshots/', import.meta.url).pathname;
if (!PASSWORD) {
  console.error('DEMO_PASSWORD est obligatoire.');
  process.exit(1);
}
mkdirSync(OUT, { recursive: true });

const browser = await chromium.launch();
const page = await browser.newPage({ viewport: { width: 1280, height: 800 }, deviceScaleFactor: 1.5, locale: 'fr-FR' });
const shot = (name, options = {}) => page.screenshot({ path: `${OUT}${name}.png`, ...options });

await page.goto(`${BASE}/login`);
await page.getByRole('heading', { name: 'Connexion' }).waitFor();
await shot('01-connexion');

await page.getByLabel('Email').fill('camille.laurent@demo.sharevault.test');
await page.getByLabel('Mot de passe').fill(PASSWORD);
await page.getByRole('button', { name: 'Se connecter' }).click();
await page.getByRole('heading', { name: 'Mes documents' }).waitFor();
await page.getByText('Contrat de prestation').waitFor();
await shot('02-documents');

await page.getByRole('link', { name: /Contrat de prestation/ }).first().click();
// Le lien actif du seed porte l'historique le plus riche (refus, accès depuis plusieurs navigateurs).
await page.getByRole('row').filter({ hasText: 'Actif' }).getByRole('button', { name: 'Journal' }).click();
await page.getByRole('button', { name: "Vérifier l'intégrité" }).click();
await page.getByText('Chaîne intègre').waitFor();
await shot('03-liens-et-journal', { fullPage: true });

await page.goto(`${BASE}/documents`);
await page.getByRole('link', { name: /Accord de confidentialité/ }).first().click();
await page.getByRole('button', { name: 'Prolonger' }).first().click();
await page.getByRole('heading', { name: 'Prolonger le lien' }).waitFor();
await shot('04-prolonger');

// Page publique : un lien protégé de Camille, vu par un visiteur sans compte.
const token = await page.evaluate(async () => {
  const session = JSON.parse(sessionStorage.getItem('sharevault.session'));
  const headers = { Authorization: `Bearer ${session.token}` };
  const documents = await (await fetch('/api/documents?size=20', { headers })).json();
  const contract = documents.content.find((d) => d.originalFilename.startsWith('Contrat'));
  const links = await (await fetch(`/api/documents/${contract.id}/links`, { headers })).json();
  return links.find((l) => l.passwordProtected && !l.revokedAt).token;
});
const visitor = await browser.newPage({ viewport: { width: 1280, height: 800 }, deviceScaleFactor: 1.5, locale: 'fr-FR' });
await visitor.goto(`${BASE}/s/${token}`);
await visitor.getByLabel('Mot de passe du lien').waitFor();
await visitor.screenshot({ path: `${OUT}05-page-publique.png` });

await browser.close();
console.log(`Captures enregistrées dans ${OUT}`);
