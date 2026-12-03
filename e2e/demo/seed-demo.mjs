// Données de démonstration : quatre profils réalistes, leurs documents, leurs liens et des consultations simulées.
// Passe uniquement par l'API publique, comme un vrai client : aucune écriture directe en base.
//
// Usage : DEMO_PASSWORD='...' node demo/seed-demo.mjs [URL]   (URL par défaut : http://127.0.0.1:8080)
import { DOCX, PDF, PNG, TXT, docx, hex, pdf, png } from './files.mjs';

const BASE = (process.argv[2] ?? 'http://127.0.0.1:8080').replace(/\/$/, '');
const PASSWORD = process.env.DEMO_PASSWORD;
if (!PASSWORD || PASSWORD.length < 12) {
  console.error('DEMO_PASSWORD (12 caractères minimum) est obligatoire : aucun mot de passe n\'est écrit dans le dépôt.');
  process.exit(1);
}

const BROWSERS = {
  chromeMac: 'Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36',
  safariIphone: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1',
  firefoxWindows: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0',
  edgeWindows: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36 Edg/131.0',
};

const inDays = (days) => new Date(Date.now() + days * 86_400_000).toISOString();
const inMinutes = (minutes) => new Date(Date.now() + minutes * 60_000).toISOString();

const mockup = png(960, 600, (x, y) => {
  if (y < 64) return hex('#0f2a4a');
  if (y < 300) return [Math.round(30 + x / 12), Math.round(90 + y / 6), 200];
  const card = Math.floor((x - 60) / 290);
  const inCard = card >= 0 && card < 3 && (x - 60) % 290 < 260 && y > 340 && y < 560;
  return inCard ? (y < 380 ? hex('#ffb547') : hex('#ffffff')) : hex('#eef2f7');
});
const palette = png(800, 300, (x) => hex(['#0f2a4a', '#1d5fa8', '#4fb3d9', '#ffb547', '#f4f1ea'][Math.floor(x / 160)]));

const PROFILES = [
  {
    email: 'camille.laurent@demo.sharevault.test',
    displayName: 'Camille Laurent',
    documents: [
      {
        name: 'Contrat de prestation - Atelier Morel.pdf', type: PDF,
        content: pdf('Contrat de prestation de services', [
          'Entre la société Atelier Morel, ci-après « le Client », et le cabinet Laurent Avocats, ci-après « le Prestataire ».',
          'Article 1 - Objet. Le Prestataire assure une mission de conseil juridique relative à la refonte des conditions générales de vente du Client.',
          'Article 2 - Durée. La mission débute le 6 janvier 2027 pour une durée de trois mois, renouvelable par avenant.',
          'Article 3 - Confidentialité. Les parties s\'engagent à ne divulguer aucune information échangée dans le cadre de la mission.',
        ]),
        links: [{ settings: { password: 'Morel-2027!', expiresAt: inDays(7) },
          visits: [['chromeMac', 'Morel-2027!'], ['safariIphone', 'mauvais-mdp'], ['safariIphone', 'Morel-2027!'], ['edgeWindows', 'Morel-2027!']] }],
      },
      {
        name: 'Accord de confidentialité (NDA).pdf', type: PDF,
        content: pdf('Accord de confidentialité', [
          'Le présent accord encadre l\'échange d\'informations confidentielles entre les parties pendant la phase de négociation.',
          'Durée de l\'obligation : cinq ans à compter de la signature.',
        ]),
        links: [{ settings: { maxViews: 1 }, visits: [['firefoxWindows'], ['chromeMac']] }],
      },
      {
        name: 'Note juridique - RGPD.docx', type: DOCX,
        content: docx('Note juridique : conformité RGPD', [
          'Objet : analyse des traitements de données du Client et des mesures à mettre en place.',
          'Recommandation 1 : tenir un registre des traitements à jour.',
          'Recommandation 2 : limiter la durée de conservation des journaux techniques.',
        ]),
        links: [{ settings: {}, visits: [['chromeMac']], revokeThenVisit: ['firefoxWindows'] }],
      },
    ],
  },
  {
    email: 'thomas.mercier@demo.sharevault.test',
    displayName: 'Thomas Mercier',
    documents: [
      {
        name: 'Offre d\'emploi - Développeur Java.pdf', type: PDF,
        content: pdf('Développeur Java Spring (H/F) - CDI', [
          'Nous recherchons un développeur Java pour rejoindre une équipe de six personnes à Lyon, télétravail deux jours par semaine.',
          'Stack : Java 21, Spring Boot, PostgreSQL, Angular, Docker, GitHub Actions.',
          'Processus : un entretien RH, un entretien technique, une rencontre avec l\'équipe.',
        ]),
        links: [{ settings: {}, visits: [['chromeMac'], ['safariIphone'], ['firefoxWindows'], ['edgeWindows'], ['safariIphone']] }],
      },
      {
        name: 'Charte télétravail 2027.docx', type: DOCX,
        content: docx('Charte télétravail 2027', [
          'Chaque salarié peut télétravailler jusqu\'à deux jours par semaine, en accord avec son responsable.',
          'Le matériel fourni reste la propriété de l\'entreprise.',
        ]),
        links: [{ settings: { expiresAt: inMinutes(2) }, visits: [['edgeWindows']] }],
      },
      {
        name: 'Planning onboarding.txt', type: TXT,
        content: Buffer.from('Semaine 1 : accueil, poste de travail, présentation des équipes.\n'
          + 'Semaine 2 : binôme sur un premier ticket.\nSemaine 3 : premier déploiement en autonomie.\n', 'utf8'),
        links: [{ settings: { maxViews: 3 }, visits: [['chromeMac'], ['safariIphone']] }],
      },
    ],
  },
  {
    email: 'ines.diallo@demo.sharevault.test',
    displayName: 'Inès Diallo',
    documents: [
      {
        name: 'Maquette accueil v3.png', type: PNG, content: mockup,
        links: [{ settings: { maxViews: 10, password: 'StudioNord-v3' },
          visits: [['chromeMac', 'StudioNord-v3'], ['safariIphone', 'StudioNord-v3'], ['chromeMac', 'StudioNord-v3'], ['firefoxWindows', 'studionord']] }],
      },
      { name: 'Palette couleurs.png', type: PNG, content: palette, links: [{ settings: {}, visits: [['chromeMac'], ['safariIphone']] }] },
      {
        name: 'Brief client - Studio Nord.pdf', type: PDF,
        content: pdf('Brief : refonte du site Studio Nord', [
          'Objectif : moderniser la page d\'accueil et mettre en avant les réalisations récentes.',
          'Livrables : maquettes desktop et mobile, palette, guide des composants.',
        ]),
        links: [],
      },
    ],
  },
  {
    email: 'lucas.bernard@demo.sharevault.test',
    displayName: 'Lucas Bernard',
    documents: [
      {
        name: 'Compte rendu AG 2026.txt', type: TXT,
        content: Buffer.from('Assemblée générale de l\'association Les Jardins Partagés\n\n'
          + 'Présents : 42 adhérents.\nRapport moral adopté à l\'unanimité.\nBudget 2027 voté.\n', 'utf8'),
        links: [{ settings: {}, visits: [['firefoxWindows'], ['safariIphone'], ['chromeMac']] }],
      },
      {
        name: 'Budget prévisionnel 2027.pdf', type: PDF,
        content: pdf('Budget prévisionnel 2027', [
          'Recettes : cotisations 4 200 euros, subvention municipale 3 000 euros.',
          'Dépenses : semences et outillage 2 800 euros, assurance 900 euros, événements 1 500 euros.',
        ]),
        links: [{ settings: {}, visits: [], revokeThenVisit: ['chromeMac'] }],
      },
    ],
  },
];

async function call(path, { method = 'GET', token, json, form, userAgent } = {}) {
  for (;;) {
    const headers = {};
    if (token) headers.Authorization = `Bearer ${token}`;
    if (json) headers['Content-Type'] = 'application/json';
    if (userAgent) headers['User-Agent'] = userAgent;
    const response = await fetch(`${BASE}${path}`, { method, headers, body: json ? JSON.stringify(json) : form });
    if (response.status !== 429) return response;
    const wait = Number(response.headers.get('Retry-After') ?? 5);
    process.stdout.write(`  limitation de débit, pause de ${wait} s\n`);
    await new Promise((resolve) => setTimeout(resolve, wait * 1000));
  }
}

async function expect(response, ...statuses) {
  if (!statuses.includes(response.status)) {
    throw new Error(`${response.url} : statut ${response.status} inattendu\n${await response.text()}`);
  }
  return response.headers.get('content-type')?.includes('json') ? response.json() : null;
}

async function visit(token, userAgentKey, password) {
  const response = await call(`/api/public/${token}/download`,
    { method: 'POST', json: { password: password ?? null }, userAgent: BROWSERS[userAgentKey] });
  await response.arrayBuffer();
}

async function seedProfile(profile) {
  const registered = await call('/api/auth/register',
    { method: 'POST', json: { email: profile.email, password: PASSWORD, displayName: profile.displayName } });
  await expect(registered, 201, 409);
  const session = await expect(await call('/api/auth/login',
    { method: 'POST', json: { email: profile.email, password: PASSWORD } }), 200);
  const auth = session.accessToken;

  const existing = await expect(await call('/api/documents?size=1', { token: auth }), 200);
  if (existing.totalElements > 0) {
    console.log(`${profile.displayName} : déjà initialisé, ignoré`);
    return;
  }
  for (const document of profile.documents) {
    const form = new FormData();
    form.append('file', new Blob([document.content], { type: document.type }), document.name);
    const created = await expect(await call('/api/documents', { method: 'POST', token: auth, form }), 201);
    for (const link of document.links) {
      const shared = await expect(await call(`/api/documents/${created.id}/links`,
        { method: 'POST', token: auth, json: link.settings }), 201);
      for (const [browser, password] of link.visits) {
        await visit(shared.token, browser, password);
      }
      if (link.revokeThenVisit) {
        await expect(await call(`/api/links/${shared.id}/revoke`, { method: 'PATCH', token: auth }), 200, 204);
        await visit(shared.token, link.revokeThenVisit[0]);
      }
    }
  }
  console.log(`${profile.displayName} (${profile.email}) : ${profile.documents.length} documents`);
}

for (const profile of PROFILES) {
  await seedProfile(profile);
}
console.log(`Données de démonstration prêtes sur ${BASE}. Mot de passe commun : celui de DEMO_PASSWORD.`);
