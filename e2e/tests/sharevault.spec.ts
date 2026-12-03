import { expect, test } from '@playwright/test';
import { createLink, download, login, newOwner, openLinksOf, uploadPdf, visitAnonymously } from './helpers';

test('un lien à une consultation fonctionne une fois puis est refusé', async ({ page, browser, request }) => {
  await login(page, await newOwner(request));
  await uploadPdf(page, 'contrat.pdf');
  await openLinksOf(page, 'contrat.pdf');
  const shareUrl = await createLink(page, { maxViews: 1 });

  const firstVisitor = await visitAnonymously(browser, shareUrl);
  await expect(firstVisitor.getByText('contrat.pdf')).toBeVisible();
  const file = await download(firstVisitor);
  expect(file.suggestedFilename()).toBe('contrat.pdf');
  await expect(firstVisitor.getByText('Téléchargement lancé')).toBeVisible();

  const secondVisitor = await visitAnonymously(browser, shareUrl);
  await expect(secondVisitor.getByText('nombre maximal de consultations')).toBeVisible();
  await expect(secondVisitor.getByRole('button', { name: 'Télécharger' })).toHaveCount(0);
});

test('un lien protégé refuse le mauvais mot de passe et accepte le bon', async ({ page, browser, request }) => {
  await login(page, await newOwner(request));
  await uploadPdf(page, 'bilan.pdf');
  await openLinksOf(page, 'bilan.pdf');
  const shareUrl = await createLink(page, { password: 'mot-de-passe-du-lien' });

  const visitor = await visitAnonymously(browser, shareUrl);
  await expect(visitor.getByLabel('Mot de passe du lien')).toBeVisible();
  await expect(visitor.getByText('bilan.pdf')).toHaveCount(0);

  await visitor.getByLabel('Mot de passe du lien').fill('mauvais-mot-de-passe');
  await visitor.getByRole('button', { name: 'Télécharger' }).click();
  await expect(visitor.getByText('Mot de passe incorrect.')).toBeVisible();

  const file = await download(visitor, 'mot-de-passe-du-lien');
  expect(file.suggestedFilename()).toBe('bilan.pdf');
});

test('un lien révoqué est refusé et le refus apparaît dans le journal', async ({ page, browser, request }) => {
  await login(page, await newOwner(request));
  await uploadPdf(page, 'devis.pdf');
  await openLinksOf(page, 'devis.pdf');
  const shareUrl = await createLink(page, {});

  page.once('dialog', (dialog) => dialog.accept());
  await page.getByRole('button', { name: 'Révoquer' }).click();
  await expect(page.getByRole('cell', { name: 'Révoqué' })).toBeVisible();

  const visitor = await visitAnonymously(browser, shareUrl);
  await expect(visitor.getByText("Ce lien est introuvable ou n'est plus valide.")).toBeVisible();

  await page.getByRole('button', { name: 'Journal' }).click();
  await expect(page.getByRole('cell', { name: 'Refusé : révoqué' })).toBeVisible();
  await page.getByRole('button', { name: "Vérifier l'intégrité" }).click();
  await expect(page.getByText('Chaîne intègre')).toBeVisible();
});
