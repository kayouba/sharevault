import { APIRequestContext, Browser, Download, Page, expect } from '@playwright/test';
import { randomUUID } from 'node:crypto';

export interface Owner {
  email: string;
  password: string;
}

/** Crée un compte neuf par test, pour que les parcours soient indépendants et rejouables. */
export async function newOwner(request: APIRequestContext): Promise<Owner> {
  const owner = { email: `e2e-${randomUUID()}@example.com`, password: `e2e-${randomUUID()}` };
  const response = await request.post('/api/auth/register', { data: { ...owner, displayName: 'E2E' } });
  expect(response.status()).toBe(201);
  return owner;
}

export async function login(page: Page, owner: Owner): Promise<void> {
  await page.goto('/login');
  await page.getByLabel('Email').fill(owner.email);
  await page.getByLabel('Mot de passe').fill(owner.password);
  await page.getByRole('button', { name: 'Se connecter' }).click();
  await expect(page).toHaveURL(/\/documents$/);
}

export async function uploadPdf(page: Page, filename: string): Promise<void> {
  await page.locator('input[type=file]').setInputFiles({
    name: filename,
    mimeType: 'application/pdf',
    buffer: Buffer.from('%PDF-1.7\nparcours de bout en bout\n'),
  });
  await expect(page.getByRole('cell', { name: filename })).toBeVisible();
}

export async function openLinksOf(page: Page, filename: string): Promise<void> {
  await page.getByRole('row', { name: new RegExp(filename) }).getByRole('link', { name: 'Liens' }).click();
  await expect(page.getByRole('heading', { name: `Liens de partage : ${filename}` })).toBeVisible();
}

/** Crée un lien depuis l'interface, puis lit son URL publique via l'API du propriétaire. */
export async function createLink(page: Page, options: { maxViews?: number; password?: string }): Promise<string> {
  if (options.maxViews !== undefined) {
    await page.getByLabel('Consultations max (optionnel)').fill(String(options.maxViews));
  }
  if (options.password !== undefined) {
    await page.getByLabel('Mot de passe (optionnel)').fill(options.password);
  }
  await page.getByRole('button', { name: 'Créer le lien' }).click();
  await expect(page.getByText('Lien créé')).toBeVisible();

  const documentId = page.url().split('/').pop();
  const token = await page.evaluate(async (id) => {
    const session = JSON.parse(sessionStorage.getItem('sharevault.session') ?? '{}') as { token?: string };
    const response = await fetch(`/api/documents/${id}/links`, {
      headers: { Authorization: `Bearer ${session.token}` },
    });
    const links = (await response.json()) as { token: string }[];
    return links[0].token;
  }, documentId);
  return `/s/${token}`;
}

/** Équivalent d'une fenêtre de navigation privée : aucun cookie ni stockage partagé avec le propriétaire. */
export async function visitAnonymously(browser: Browser, shareUrl: string): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await page.goto(shareUrl);
  return page;
}

export async function download(page: Page, password?: string): Promise<Download> {
  if (password !== undefined) {
    await page.getByLabel('Mot de passe du lien').fill(password);
  }
  const downloadEvent = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Télécharger' }).click();
  return downloadEvent;
}
