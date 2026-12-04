# ShareVault

[![CI](https://github.com/kayouba/sharevault/actions/workflows/ci.yml/badge.svg)](https://github.com/kayouba/sharevault/actions/workflows/ci.yml)
[![Démo en ligne](https://img.shields.io/badge/d%C3%A9mo-en%20ligne-2ea44f)](https://sharevault-9ea5.onrender.com)

<!--
  Badges SonarCloud à activer après la création du projet SonarCloud (secret SONAR_TOKEN) :
  remplacer <cle-sonar> puis sortir ces lignes du commentaire.

[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=<cle-sonar>&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=<cle-sonar>)
[![Coverage](https://sonarcloud.io/api/project_badges/measure?project=<cle-sonar>&metric=coverage)](https://sonarcloud.io/summary/new_code?id=<cle-sonar>)
-->

**Partage de documents à accès contrôlé, avec un journal d'accès vérifiable.**

Un utilisateur dépose un document et crée des liens de partage soumis à des règles : date d'expiration, nombre de consultations, mot de passe, révocation immédiate. Chaque tentative d'accès, accordée ou refusée, est inscrite dans un journal chaîné par hash que le propriétaire peut vérifier.

Le cœur du projet n'est pas l'upload : c'est **l'évaluation d'une autorisation à l'instant de la requête**, sûre quand plusieurs personnes cliquent en même temps, et **la preuve que le journal d'accès n'a pas été modifié**.

Projet personnel de Kayou Ba : Java 21, Spring Boot 3, PostgreSQL, Angular, Docker, GitHub Actions.

![Liens d'un document et journal d'accès vérifié](docs/screenshots/03-liens-et-journal.png)

## Essayer la démo

> Démonstration en ligne : **[sharevault-9ea5.onrender.com](https://sharevault-9ea5.onrender.com)** (hébergement Render et base Neon, offres gratuites).

Quatre comptes de démonstration sont déjà remplis, avec des documents, des liens dans tous les états possibles et des journaux d'accès. Mot de passe commun : **`ShareVault-Demo-2027`**

| Compte | Profil | Ce que vous y verrez |
|---|---|---|
| `camille.laurent@demo.sharevault.test` | Avocate | Contrat protégé par mot de passe avec expiration, accord de confidentialité au quota atteint, note RGPD révoquée |
| `thomas.mercier@demo.sharevault.test` | Responsable RH | Offre d'emploi très consultée, charte à durée courte, planning au quota partiel |
| `ines.diallo@demo.sharevault.test` | Designer freelance | Maquette et palette en PNG, tentative avec un mauvais mot de passe dans le journal |
| `lucas.bernard@demo.sharevault.test` | Trésorier d'association | Compte rendu consulté, budget révoqué avant tout accès |

Mots de passe des liens protégés, à saisir côté visiteur : `Morel-2027!` (contrat de Camille) et `StudioNord-v3` (maquette d'Inès).

Ces comptes sont publics : n'y déposez rien de personnel. Les données de démonstration sont recréées régulièrement. Vous pouvez aussi créer votre propre compte depuis la page d'inscription.

## Scénario de démonstration : deux points de vue

Ouvrez deux fenêtres côte à côte : une fenêtre normale pour **Camille, la propriétaire**, et une fenêtre de navigation privée pour **son client, le destinataire**, qui n'a pas de compte.

| Étape | Camille (propriétaire) | Le client (fenêtre privée) |
|---|---|---|
| 1. Découvrir | Se connecte, ouvre « Contrat de prestation » : compteurs, liens, journal d'accès existant | |
| 2. Partager | Crée un lien : expiration demain, **2** consultations, mot de passe `Signature-2027`. Le lien est copié automatiquement | |
| 3. Ouvrir | | Colle l'URL : « Document protégé », le nom du fichier n'est pas révélé avant le mot de passe |
| 4. Se tromper | | Saisit un mauvais mot de passe : « Mot de passe incorrect » |
| 5. Télécharger | | Saisit `Signature-2027` : le PDF se télécharge |
| 6. Suivre | Rafraîchit : **1 / 2**. Le journal montre le refus puis l'accès, avec le navigateur. « Vérifier l'intégrité » : chaîne intègre | |
| 7. Épuiser | | Télécharge une deuxième fois, puis une troisième : « Quota atteint » |
| 8. Prolonger | Clique sur « Prolonger » et passe le quota à 5 : même URL, le lien redevient actif | Recharge : le téléchargement fonctionne à nouveau |
| 9. Révoquer | Révoque le lien | Recharge : « Lien indisponible » |
| 10. Comparer | | Modifie une lettre du token dans l'URL : **exactement le même écran** |
| 11. Se rattraper | Clique sur « Annuler » dans la notification (ou « Annuler la révocation », 10 minutes maximum) | Recharge : le lien fonctionne à nouveau |

L'étape 10 est un choix de sécurité : un lien révoqué, expiré ou inexistant produit la même réponse, au même octet près. Quelqu'un qui teste des tokens au hasard ne peut pas savoir s'il est tombé sur un lien qui a existé.

<details>
<summary>Autres captures d'écran</summary>

| Connexion | Mes documents |
|---|---|
| ![Connexion](docs/screenshots/01-connexion.png) | ![Mes documents](docs/screenshots/02-documents.png) |

| Prolonger un lien | Page publique d'un lien protégé |
|---|---|
| ![Prolonger un lien](docs/screenshots/04-prolonger.png) | ![Page publique](docs/screenshots/05-page-publique.png) |

</details>

## Ce que le projet met en œuvre

- **Concurrence.** Le compteur de consultations avance par un `UPDATE` conditionnel unique, jamais `SELECT` puis `UPDATE`. Un test lance 10 téléchargements simultanés sur un lien à une consultation : un seul passe.
- **Journal chaîné.** Chaque entrée contient le hash SHA-256 de la précédente, sous verrou consultatif PostgreSQL. Un trigger interdit `UPDATE`, `DELETE` et `TRUNCATE`, et un endpoint recalcule la chaîne pour signaler la première rupture.
- **Sécurité.** Réponse identique pour les refus qui révéleraient l'existence d'un lien, IP hachée par HMAC, type de fichier vérifié par sa signature binaire, limitation de débit, CSP stricte, aucun secret dans le dépôt.
- **Logique métier isolée.** `AccessEvaluator` ne dépend ni de Spring Web ni de JPA, et reçoit une horloge injectée : les cas limites d'expiration se testent à la seconde près.
- **Qualité.** 165 tests backend (unitaires, `@WebMvcTest`, intégration Testcontainers sur un vrai PostgreSQL), 62 tests Angular, 3 parcours Playwright. Checkstyle et seuil de couverture JaCoCo bloquants.
- **Intégration et déploiement continus.** Chaque push passe par 5 jobs GitHub Actions, dont les tests de bout en bout sur la stack Docker Compose complète ; Render ne redéploie que si tout est vert.
- **Mise en production réelle, à coût nul.** Render pour l'application, Neon pour PostgreSQL, UptimeRobot pour la surveillance. Démarrage ramené de 5 min 30 à 1 min 30 sur un dixième de CPU (JIT C1, GC série, cache de classes CDS), base qui s'endort pour tenir dans son quota, secrets générés par l'hébergeur.
- **Décisions documentées.** Les 16 choix d'architecture, leurs alternatives et leurs limites sont expliqués dans [docs/decisions.md](docs/decisions.md).

## Fonctionnalités

- Inscription et connexion (JWT).
- Dépôt de documents (PDF, PNG, JPEG, TXT, DOCX, 10 Mo maximum), liste paginée, suppression qui révoque les liens actifs.
- Liens de partage avec expiration, quota de consultations et mot de passe, tous optionnels.
- Révocation immédiate, annulable pendant 10 minutes en cas d'erreur.
- Prolongation d'un lien (date ou quota), y compris expiré ou épuisé, sans changer son URL.
- Page publique de téléchargement, sans compte.
- Journal d'accès par lien : résultat, date, IP hachée, navigateur, vérification d'intégrité.

## Architecture

```mermaid
flowchart LR
    V[Navigateur] -->|HTTPS| N[Nginx<br/>fichiers Angular<br/>en-têtes de sécurité]
    N -->|/api| B[Spring Boot<br/>JWT, règles d'accès,<br/>audit, limitation de débit]
    B --> P[(PostgreSQL 16<br/>Flyway, trigger d'audit)]
    B --> F[(Volume fichiers)]
```

C'est l'architecture lancée par Docker Compose. La démonstration en ligne utilise une variante adaptée à l'offre gratuite de Render (voir [Déploiement](#déploiement)).

| Couche | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security (JWT HS256), Spring Data JPA, Flyway, MapStruct, Bucket4j, Springdoc OpenAPI |
| Base | PostgreSQL 16 |
| Frontend | Angular 22 (standalone, signals, zoneless), Angular Material, Reactive Forms |
| Tests | JUnit 5, Mockito, AssertJ, Testcontainers, spring-security-test, Vitest, Playwright |
| Qualité | Checkstyle, JaCoCo (80 % minimum sur `service`), ESLint, SonarCloud (prêt, activé par jeton) |
| Infra | Dockerfiles multi-étapes non root, Docker Compose, GitHub Actions, Render, Neon, UptimeRobot |

Le parcours d'un téléchargement public :

1. `AccessEvaluator` applique les règles dans l'ordre : token inconnu, révoqué, expiré, quota atteint, mauvais mot de passe.
2. Si l'accès est accordé, un `UPDATE` conditionnel unique consomme une consultation. Si aucune ligne n'est modifiée, une requête concurrente a gagné : le lien est relu pour journaliser le vrai motif.
3. `AuditService` ajoute l'entrée en fin de chaîne du lien, sous verrou consultatif PostgreSQL.
4. Le fichier est envoyé en pièce jointe, sans mise en cache.

## Sécurité

- Réponse strictement identique (404, même corps) pour un lien inexistant, révoqué ou expiré.
- Incrément du compteur par `UPDATE` atomique, jamais `SELECT` puis `UPDATE`.
- Prolongation et annulation de révocation sous verrou de ligne ; `@DynamicUpdate` pour qu'une modification n'écrase jamais une autre.
- Annulation de révocation limitée à 10 minutes, et impossible pour un document supprimé.
- Tokens de 32 octets tirés par `SecureRandom`, encodés en Base64 URL-safe.
- Adresse IP jamais stockée ni journalisée en clair : HMAC-SHA256 avec un sel secret.
- Journal en insertion seule : aucun endpoint de modification, trigger PostgreSQL contre `UPDATE`, `DELETE` et `TRUNCATE`.
- Mots de passe des comptes et des liens hachés en BCrypt ; temps de réponse identique pour un email inconnu.
- Type de fichier vérifié par sa signature binaire, pas par le type annoncé ; taille contrôlée pendant la copie.
- Limitation de débit par IP hachée sur les endpoints publics et d'authentification.
- Secrets uniquement par variables d'environnement.
- Journaux Nginx sans adresse IP et sans token de partage.
- CSP stricte sur les scripts, `Referrer-Policy: no-referrer` (les URL de partage sont des secrets), `X-Frame-Options: DENY`, `nosniff`. Le backend n'est pas exposé directement.

## API

Swagger UI : http://localhost:8080/swagger-ui.html une fois la stack lancée. Résumé :

| Méthode | Chemin | Accès |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | public |
| GET | `/api/auth/me` | authentifié |
| POST, GET | `/api/documents` | propriétaire |
| GET, DELETE | `/api/documents/{id}` | propriétaire |
| POST, GET | `/api/documents/{id}/links` | propriétaire |
| PATCH | `/api/links/{id}/revoke`, `/api/links/{id}/extend`, `/api/links/{id}/restore` | propriétaire |
| GET | `/api/links/{id}/access-log`, `/api/links/{id}/audit-integrity` | propriétaire |
| GET | `/api/public/{token}` | public |
| POST | `/api/public/{token}/download` | public |

Les erreurs suivent la RFC 7807 (`application/problem+json`).

## Lancer le projet en local

Prérequis : Docker avec Docker Compose.

```bash
cp .env.example .env
```

Remplacer ensuite chaque valeur de `.env` par un secret aléatoire (par exemple `openssl rand -base64 48`), puis :

```bash
docker compose up --build
```

L'application est disponible sur http://localhost:8080. La stack refuse de démarrer si un secret manque.

Pour remplir l'instance avec les comptes de démonstration (Node 22 ou plus récent) :

```bash
cd e2e && npm ci && DEMO_PASSWORD='ShareVault-Demo-2027' npm run seed:demo -- http://localhost:8080
```

Le script passe uniquement par l'API, comme un vrai client. Il génère de vrais fichiers PDF, PNG, DOCX et texte, et simule des consultations depuis plusieurs navigateurs. Le relancer ne crée pas de doublons. Avec Docker Compose, les fichiers sont stockés sur un volume : les documents de démonstration restent téléchargeables.

Pour régénérer les captures d'écran du README sur une instance remplie :

```bash
cd e2e && npx playwright install chromium && DEMO_PASSWORD='ShareVault-Demo-2027' npm run screenshots -- http://localhost:8080
```

Développement du front avec rechargement à chaud :

```bash
cd frontend && npm start
```

Le serveur Angular (http://localhost:4200) relaie `/api` vers la stack Docker Compose (http://127.0.0.1:8080).

## Tests

```bash
cd backend && ./mvnw verify
```

Checkstyle, 165 tests (unitaires, `@WebMvcTest`, intégration Testcontainers) et seuil JaCoCo. Docker doit tourner pour Testcontainers.

```bash
cd frontend && npm ci && npx ng lint && npx ng test --watch=false
```

```bash
cd e2e && npm ci && npx playwright install chromium && npx playwright test
```

Les trois parcours Playwright tournent sur la stack lancée par `docker compose up` : lien à une consultation, lien protégé par mot de passe, révocation visible dans le journal.

## Intégration continue

Le pipeline [ci.yml](.github/workflows/ci.yml) tourne à chaque push et à chaque pull request :

```mermaid
flowchart LR
    P[Push sur GitHub] --> B[Backend<br/>Checkstyle, 165 tests,<br/>seuil JaCoCo]
    P --> F[Frontend<br/>ESLint, 62 tests,<br/>build de production]
    B --> S[SonarCloud<br/>si un jeton est configuré]
    B --> E[Bout en bout<br/>Docker Compose complet,<br/>3 parcours Playwright]
    F --> E
    E --> I[Images Docker<br/>backend, frontend,<br/>image Render]
    I --> R[Render redéploie<br/>seulement si tout est vert]
```

- Les tests d'intégration démarrent un vrai PostgreSQL avec Testcontainers, sur le Docker du runner.
- Le job de bout en bout génère des secrets jetables pour ce seul run, lance toute la stack et conserve les journaux et le rapport Playwright en cas d'échec.
- Les trois images sont construites à chaque push sur `main`, y compris l'image unique de Render : un problème de build est vu avant le déploiement.

## Déploiement

```mermaid
flowchart LR
    V[Visiteur] -->|HTTPS| C[Cloudflare<br/>répartiteur Render]
    C --> R[Render, offre gratuite<br/>Spring Boot sert l'API<br/>et le front Angular]
    R -->|TLS obligatoire| N[(Neon, offre gratuite<br/>PostgreSQL 16)]
    U[UptimeRobot<br/>toutes les 5 minutes] -->|HEAD /| C
    G[GitHub Actions] -->|CI verte| R
```

La démonstration tourne uniquement sur des offres gratuites :

- **Render**, décrit dans [render.yaml](render.yaml) (Blueprint) : une image unique ([render.Dockerfile](render.Dockerfile)) où Spring Boot sert l'API et le front Angular, avec les mêmes en-têtes de sécurité que Nginx ;
- **Neon** : PostgreSQL 16 sans date d'expiration, joint en TLS obligatoire (`DB_SSL_MODE=require`) ;
- **un moniteur externe** (UptimeRobot) qui appelle la page d'accueil toutes les 5 minutes, pour que le service ne s'endorme pas.

L'offre gratuite de Render n'a ni disque persistant ni réseau privé entrant : les fichiers sont donc stockés dans PostgreSQL (`STORAGE_TYPE=database`), et l'IP du visiteur est lue dans `CF-Connecting-IP`, que Cloudflare écrase à chaque requête. `JWT_SECRET` et `IP_HASH_SALT` sont générés par Render ; les identifiants Neon sont saisis dans le tableau de bord de Render. Le service ne redéploie que si la CI est verte.

La base Neon, elle, peut s'endormir : son quota gratuit (100 heures de calcul par mois) ne suffirait pas à la garder allumée en continu. Le contrôle de santé de Render vise donc `/actuator/health/liveness`, qui n'interroge pas la base, et le pool de connexions ne garde aucune connexion ouverte au repos. La base se réveille en moins d'une seconde à la première requête.

Pour déployer : créer une base Neon (région Frankfurt, hôte direct sans `-pooler`), puis sur Render « New » et « Blueprint », choisir le dépôt et renseigner `DB_HOST`, `DB_NAME`, `DB_USERNAME` et `DB_PASSWORD`. Puis remplir la démo :

```bash
cd e2e && DEMO_PASSWORD='ShareVault-Demo-2027' npm run seed:demo -- https://<adresse-du-service>.onrender.com
```

Limites des offres gratuites : 1 Go de stockage chez Neon, un dixième de CPU et 512 Mo de mémoire chez Render. Si le moniteur s'arrête, le service se rendort après 15 minutes sans visite et met environ une minute et demie à se réveiller.

Trois problèmes rencontrés pendant la mise en ligne, et ce qui les empêche de revenir :

- **Démarrage de 5 min 30 sur un dixième de CPU**, mesuré avec `docker run --cpus=0.1 --memory=512m`. Corrigé par le JIT C1, le GC série et un cache CDS créé pendant le build : 1 min 30 et 185 Mo.
- **Build Render en échec** : `idle-timeout: 60s` est lié directement sur Hikari, qui attend des millisecondes. Le job « Images Docker » l'a aussi détecté ; un test démarre désormais l'application avec le profil `render-free`.
- **Fausse alerte d'indisponibilité** : UptimeRobot vérifie en `HEAD`, que Spring Security refusait sur les pages publiques autorisées en `GET`. Corrigé et couvert par un test.

## Limites connues

- **Journal d'audit.** Le chaînage prouve la cohérence interne du journal, pas son inviolabilité : un attaquant maître de la base peut désactiver le trigger et recalculer toute la chaîne. Une protection réelle exigerait un ancrage externe périodique du dernier hash.
- **Tentatives sur un token inexistant.** Elles sont journalisées hors de toute chaîne, puisqu'elles ne concernent aucun lien.
- **Comptes de démonstration publics.** Leur mot de passe est publié volontairement : n'importe qui peut y déposer un fichier ou supprimer un document. La démo est donc recréée régulièrement avec le seed.
- **Limitation de débit en mémoire.** Elle suppose une seule instance du backend ; avec plusieurs instances, chaque instance aurait ses propres compteurs.
- **DOCX.** Un DOCX est une archive ZIP : son contenu interne n'est pas vérifié. Le fichier est toujours servi en téléchargement et jamais interprété par le serveur.
- **Fichiers orphelins.** Avec le stockage disque, si l'enregistrement en base échoue après l'écriture du fichier, celui-ci reste sur le disque sans être référencé. Le stockage en base, utilisé sur Render, n'a pas ce défaut.
- **Affichage dans le front.** L'état d'un lien et le bouton d'annulation de révocation sont calculés avec l'horloge du navigateur ; la décision reste celle du serveur.
- **CSP.** `style-src` autorise `'unsafe-inline'` pour les styles injectés par Angular Material.

## Structure du dépôt

```
backend/          API Spring Boot, migrations Flyway, tests
frontend/         application Angular, configuration Nginx
e2e/              parcours Playwright, données de démonstration, captures d'écran
docs/             decisions.md (choix techniques argumentés), captures
render.yaml       Blueprint Render (démo gratuite, base chez Neon)
render.Dockerfile image unique API et front pour Render
.github/          pipeline CI
```
