# Décisions d'architecture

Chaque entrée suit le même format : contexte, options envisagées, choix, conséquences.

---

## 1. Réponse uniforme pour les motifs de refus

**Contexte.** L'accès public se fait par un token dans l'URL. Un attaquant peut tester des tokens au hasard et observer les réponses.

**Options.**
- Un statut par motif (404 inexistant, 403 révoqué, 410 expiré) : clair pour le visiteur légitime.
- Une réponse identique pour tous les motifs qui révèlent l'existence d'un lien.

**Choix.** `NOT_FOUND`, `REVOKED` et `EXPIRED` renvoient exactement la même réponse : 404, même corps ProblemDetail, même type de contenu. Un test de contrôleur compare les trois réponses octet par octet. Le motif exact n'est écrit que dans le journal, visible du seul propriétaire.

**Conséquences.** Un visiteur légitime ne sait pas si le lien a expiré ou a été révoqué. Il reste un léger écart de temps de réponse entre un token inconnu (pas de verrou d'audit) et un lien existant, de l'ordre de la milliseconde ; la limitation de débit et l'entropie du token (256 bits) le rendent inexploitable.

## 2. Chaînage de hash plutôt qu'un simple journal, et sa limite réelle

**Contexte.** Le propriétaire doit pouvoir faire confiance au journal des accès à son document.

**Options.**
- Une table de journal classique.
- Une table en insertion seule, protégée par un trigger.
- Un chaînage de hash : chaque entrée contient le hash de la précédente.

**Choix.** Les trois protections combinées : insertion seule côté application (aucun endpoint de modification), trigger PostgreSQL qui bloque `UPDATE`, `DELETE` et `TRUNCATE`, et chaînage SHA-256 vérifiable par un endpoint qui signale la première rupture.

**Conséquences.** Une modification ou une suppression passée est détectée. **Limite assumée :** un attaquant qui contrôle entièrement la base peut désactiver le trigger et recalculer toute la chaîne. Le mécanisme prouve la cohérence interne du journal, pas son inviolabilité. Une vraie garantie demanderait un ancrage externe périodique du dernier hash (horodatage tiers, publication), ou un HMAC dont la clé est hors de la base.

## 3. IP hachée plutôt que stockée en clair

**Contexte.** L'adresse IP est une donnée personnelle au sens du RGPD, mais elle sert à reconnaître des accès répétés et à limiter le débit.

**Options.**
- Stocker l'IP en clair.
- Ne rien stocker.
- Stocker un hash avec sel applicatif.

**Choix.** HMAC-SHA256 de l'IP, avec un sel fourni par la variable d'environnement `IP_HASH_SALT` (32 caractères minimum, contrôlés au démarrage). L'IP n'apparaît ni en base ni dans les logs. Le HMAC est préféré à `SHA256(sel + ip)`, car c'est la construction standard d'un hachage à clé.

**Conséquences.** Le propriétaire reconnaît un même visiteur sans connaître son adresse. L'espace des IPv4 étant petit (environ 4 milliards d'adresses), la protection repose entièrement sur le secret du sel : une fuite du sel permettrait de retrouver les IP par force brute.

## 4. Incrément atomique du compteur et traitement de la concurrence

**Contexte.** Deux requêtes simultanées sur un lien à une consultation restante ne doivent pas aboutir toutes les deux.

**Options.**
- `SELECT` puis `UPDATE` : les deux requêtes lisent le même compteur et passent toutes les deux.
- Verrou optimiste (`@Version`) : une des requêtes échoue et doit être rejouée.
- `UPDATE` conditionnel unique.

**Choix.** Une seule instruction : `UPDATE share_link SET view_count = view_count + 1 WHERE id = ? AND revoked_at IS NULL AND (expires_at IS NULL OR expires_at > ?) AND (max_views IS NULL OR view_count < max_views)`, avec vérification du nombre de lignes modifiées. Si aucune ligne n'est modifiée, le lien est relu et réévalué pour journaliser le vrai motif. Défense en profondeur : contrainte `CHECK (view_count <= max_views)` en base, et colonne `view_count` non modifiable par Hibernate.

**Conséquences.** Le verrou de ligne de PostgreSQL sérialise les requêtes sans exception à gérer. Un test Testcontainers lance 10 téléchargements simultanés : un seul est accordé, et la chaîne d'audit reste valide.

## 5. `AccessEvaluator` isolé du framework, avec horloge injectée

**Contexte.** Les règles d'accès sont le cœur du projet et doivent être testées finement, notamment aux frontières de l'expiration.

**Options.**
- Logique dans le contrôleur ou dans un service lié à JPA.
- Classe pure, sans Spring Web ni JPA, qui reçoit un instantané du lien et un `Clock`.

**Choix.** `AccessEvaluator` reçoit un `LinkSnapshot` (record) et un mot de passe, et dépend seulement d'un `Clock` et d'un `PasswordEncoder`. Il ne consomme pas de vue : l'incrément reste à l'appelant.

**Conséquences.** Les 13 tests de l'évaluateur tournent en quelques millisecondes, avec une heure fixe : « expiré depuis une seconde », « expire dans une seconde », « expire exactement maintenant ». L'expiration utilise la même règle (`now >= expiresAt`) que la clause SQL de l'incrément, pour qu'ils ne se contredisent jamais.

## 6. Monolithe plutôt que microservices

**Contexte.** Un seul développeur, un périmètre restreint, une démonstration publique.

**Options.**
- Microservices (authentification, documents, accès public, audit).
- Monolithe modulaire, déployé en une seule application.

**Choix.** Un monolithe Spring Boot, découpé en packages (`domain`, `repository`, `service`, `security`, `web`).

**Conséquences.** Les transactions couvrent naturellement l'accès, l'incrément et l'audit. Pas de réseau entre services, pas de cohérence à éventuellement rattraper, un seul point de déploiement. La limitation de débit en mémoire suppose une seule instance (voir les limites connues du README).

## 7. Stockage disque plutôt qu'objet en v1

**Contexte.** Les fichiers déposés doivent être conservés hors de la base.

**Options.**
- Stockage objet (S3 ou équivalent).
- Volume disque monté dans le conteneur.

**Choix.** Un volume Docker, derrière l'interface `StorageService`. Les fichiers sont nommés par une clé aléatoire de 256 bits ; une clé qui ne respecte pas le format attendu est refusée avant toute construction de chemin.

**Conséquences.** Aucun service externe à configurer pour la démonstration. Passer à un stockage objet ne demandera qu'une seconde implémentation de `StorageService`. Si l'insertion en base échoue après l'écriture du fichier, un fichier orphelin reste sur le disque : sans conséquence pour la sécurité (sa clé n'est référencée nulle part), mais à nettoyer périodiquement en production.

## 8. Seuil de couverture appliqué au package `service` plutôt qu'au projet entier

**Contexte.** La couverture doit faire échouer le build en dessous d'un seuil.

**Options.**
- Un seuil global sur tout le projet.
- Un seuil ciblé sur la logique métier.

**Choix.** 80 % des lignes du package `service`, vérifié par JaCoCo dans `mvn verify`. Le seuil a été vérifié en le montant temporairement à 95 % : le build échoue bien.

**Conséquences.** Les DTO, la configuration et les entités ne gonflent ni ne plombent artificiellement le chiffre. La couverture ne prouve pas à elle seule la qualité des tests : les mécanismes critiques (verrou d'audit, relecture après incrément) ont été vérifiés en les désactivant temporairement pour constater l'échec du test.

---

## Décisions prises pendant le développement

## 9. Chaîne d'audit par lien plutôt que globale

**Contexte.** La spécification ne précisait pas si la chaîne de hash est unique ou propre à chaque lien.

**Options.**
- Une chaîne globale : elle couvre tout, mais vérifier un lien oblige à lire les entrées des autres propriétaires.
- Une chaîne par lien.

**Choix.** Une chaîne par lien, protégée par un verrou consultatif `pg_advisory_xact_lock` dont la clé dérive de l'identifiant du lien.

**Conséquences.** Chaque propriétaire vérifie ses liens sans voir les données des autres, et deux liens différents ne se bloquent jamais. Les tentatives sur un token inexistant (`NOT_FOUND`) n'appartiennent à aucun lien : elles sont journalisées hors chaîne.

## 10. Statuts distincts pour le quota atteint et le mauvais mot de passe

**Contexte.** La réponse uniforme ne concerne que les cas qui révèlent l'existence d'un lien à un inconnu.

**Choix.** `QUOTA_EXCEEDED` renvoie 410, `BAD_PASSWORD` renvoie 401.

**Conséquences.** Ces deux cas ne surviennent que pour un lien valide, déjà connu de la personne qui a reçu l'URL : les distinguer n'aide pas un attaquant qui énumère des tokens, et améliore l'expérience du visiteur légitime. Côté front, un 401 sur l'accès public ne déconnecte jamais le propriétaire.

## 11. JWT en en-tête et en `sessionStorage` plutôt qu'en cookie

**Contexte.** Le front doit conserver le token d'authentification.

**Options.**
- Cookie `HttpOnly` : illisible par le JavaScript, mais envoyé automatiquement, donc protection CSRF nécessaire.
- En-tête `Authorization: Bearer`, token en `localStorage` ou `sessionStorage`.

**Choix.** En-tête `Bearer`, token en `sessionStorage` (effacé à la fermeture de l'onglet). L'interceptor n'envoie le token qu'aux URL relatives `/api/` qui l'exigent.

**Conséquences.** Pas de CSRF possible. En contrepartie, une faille XSS permettrait de lire le token : le risque est réduit par l'échappement par défaut d'Angular, une CSP stricte sur les scripts, et une durée de vie du token d'une heure.

## 12. Politique de sécurité du contenu (CSP)

**Contexte.** Nginx sert le front et doit limiter l'impact d'une éventuelle injection.

**Choix.** `script-src 'self'`, `connect-src 'self'`, `frame-ancestors 'none'`, `object-src 'none'`, et `style-src 'self' 'unsafe-inline'` avec les polices Google. L'inlining du CSS critique par Angular est désactivé, car il repose sur un attribut `onload` bloqué par la CSP.

**Conséquences.** Aucun script en ligne ni externe ne peut s'exécuter. `'unsafe-inline'` reste nécessaire pour les styles injectés par Angular Material : une injection de CSS est bien moins grave qu'une injection de script. Amélioration possible : nonce par requête avec l'option `autoCsp` d'Angular.

## 13. Adresse IP réelle derrière le proxy

**Contexte.** La limitation de débit et le journal ont besoin de l'IP du visiteur, alors que le backend ne voit que Nginx.

**Choix.** Nginx écrase `X-Forwarded-For` avec l'adresse qu'il voit, au lieu de compléter celle envoyée par le client. Le backend (stratégie `native` de Tomcat) ne fait confiance à cet en-tête que pour les adresses privées, et son port n'est pas publié par Docker Compose.

**Conséquences.** Un client ne peut pas inventer son IP pour contourner la limitation de débit : vérifié en envoyant un `X-Forwarded-For` arbitraire, qui donne la même IP hachée qu'une requête normale.

Sur Render (voir la décision 14), il n'y a pas de Nginx : le trafic passe par Cloudflare puis le répartiteur de Render. Render complète `X-Forwarded-For` sans filtrer la valeur envoyée par le client, alors que Cloudflare écrase `CF-Connecting-IP` à chaque requête. Tomcat lit donc ce seul en-tête (profil `render-free`). Vérifié : un `X-Forwarded-For` ajouté ne change pas l'IP hachée, deux `CF-Connecting-IP` différents donnent deux hachés différents.

Les journaux Nginx n'enregistrent ni l'adresse IP ni le token des URL de partage. Les messages de niveau `error` de Nginx contenant l'IP du client, seuls les incidents critiques sont journalisés : le diagnostic d'une panne passe par les journaux du backend.

## 14. Déploiement gratuit sur Render, en image unique

**Contexte.** La démonstration doit être en ligne et gratuite. L'offre gratuite de Render n'a ni service privé, ni disque persistant : un service gratuit ne reçoit pas de trafic du réseau privé, et ses fichiers locaux disparaissent à chaque mise en veille.

**Options.**
- Offre payante (environ 20 $ par mois) : Nginx public, backend privé avec disque, architecture identique au local.
- Nginx et backend en deux services gratuits : le backend serait public, contournerait Nginx, et ne verrait que l'IP de Nginx, donc une limitation de débit commune à tous les visiteurs.
- Une image unique : Spring Boot sert aussi le front, et les fichiers sont stockés en base.

**Choix.** L'image unique, décrite par un Blueprint (`render.yaml`, `render.Dockerfile`) :
- le build Angular est copié dans les ressources statiques de Spring, et `SpaController` renvoie l'application sur ses routes ;
- Spring Security pose les mêmes en-têtes que Nginx (CSP, `Referrer-Policy`, `Permissions-Policy`). En local, Nginx masque ceux du backend pour rester la seule source ;
- `DatabaseStorageService` stocke le contenu dans la table `stored_file_content`, choisi par `sharevault.storage.type=database` ;
- l'URL de la base est construite à partir de `DB_HOST`, `DB_PORT` et `DB_NAME`, car Render ne fournit pas d'URL JDBC.

**Conséquences.**
- Le stockage en base rejoint la transaction de l'envoi : un document et son contenu sont enregistrés ou annulés ensemble, sans fichier orphelin (testé).
- Chaque fichier est chargé en mémoire à l'envoi et au téléchargement, ce qui reste raisonnable avec la limite de 10 Mo, mais pas pour de gros fichiers ni de nombreux téléchargements simultanés.
- Mise en veille après 15 minutes sans visite, base supprimée après 30 jours : la démonstration doit être recréée chaque mois.
- Un dixième de CPU : Spring Boot y démarrait en plus de 5 minutes (mesuré avec `docker run --cpus=0.1 --memory=512m`). Le JIT C1 seul, le GC série et un cache de classes CDS créé pendant le build ramènent ce temps à 1 min 30 environ, pour 185 Mo de mémoire. Le CDS s'entraîne sans base : Flyway et la validation du schéma sont coupés pendant cet unique démarrage de build.
- Le passage à l'offre payante ne demande que de revenir à deux services : les images Nginx et backend restent celles de Docker Compose.

## 15. Prolonger un lien et annuler une révocation

**Contexte.** Un propriétaire veut laisser plus de temps ou plus de consultations à son destinataire sans lui renvoyer une nouvelle URL, et corriger une révocation faite par erreur.

**Options.**
- Créer un nouveau lien à chaque fois : simple et sûr, mais le destinataire doit recevoir une nouvelle URL.
- Modifier le lien existant sans restriction.
- Modifier le lien existant dans des limites strictes.

**Choix.** Des modifications encadrées, sur la même URL :
- **Prolonger** (`PATCH /api/links/{id}/extend`) : la date d'expiration ne peut qu'avancer, le quota ne peut qu'augmenter. Un lien expiré ou au quota atteint redevient utilisable ; un lien révoqué, jamais. On ne peut pas ajouter de limite à un lien qui n'en a pas : ce serait une restriction, pas une prolongation.
- **Annuler une révocation** (`PATCH /api/links/{id}/restore`) : seulement dans les 10 minutes, le temps de corriger une erreur de clic. Au-delà, il faut créer un nouveau lien, car on révoque souvent une URL parce qu'elle a fuité. Jamais pour un document supprimé : la page publique ne contrôle pas la suppression, elle repose sur la révocation des liens.
- Les modifications ne sont pas inscrites dans le journal chaîné, qui reste le journal des tentatives d'accès décrit par la spécification. La date de dernière modification (`updated_at`) est affichée sur le lien.

**Concurrence.**
- La vérification des règles et la modification se font sous verrou de ligne (`SELECT ... FOR UPDATE`) ; un téléchargement concurrent attend la fin de la transaction, puis voit les nouvelles limites.
- `@DynamicUpdate` sur `ShareLink` : un `UPDATE` ne réécrit que les colonnes modifiées. Sans lui, révoquer un lien chargé avant une prolongation concurrente réécrirait l'ancien quota. Un test Testcontainers reproduit ce cas, et échoue bien quand on retire l'annotation.

**Conséquences.** Le destinataire garde son URL. Une révocation reste définitive passé 10 minutes. Le bouton d'annulation est affiché d'après l'horloge du navigateur, mais seul le serveur décide.

## 16. Base chez Neon et service tenu éveillé

**Contexte.** Sur l'offre gratuite de Render, le service s'endort après 15 minutes sans visite (une minute et demie d'attente au réveil) et la base est supprimée 30 jours après sa création. Pour une démonstration partagée sur un CV, les deux défauts sont gênants.

**Choix.**
- Base PostgreSQL chez Neon, en offre gratuite sans date d'expiration, jointe en TLS obligatoire (`DB_SSL_MODE=require`, `prefer` par défaut en local).
- Un moniteur externe (UptimeRobot) appelle la page d'accueil toutes les 5 minutes : Render compte 750 heures gratuites par mois, assez pour un service allumé en continu.
- La base, elle, doit pouvoir s'endormir : le quota gratuit de Neon est de 100 heures de calcul par mois, alors qu'une base allumée en continu en consommerait environ 186. D'où trois réglages :
  - le moniteur appelle la page d'accueil, servie sans requête SQL ;
  - le contrôle de santé de Render vise `/actuator/health/liveness`, qui n'inclut pas l'indicateur `db` (testé) ;
  - en profil `render-free`, Hikari ne garde aucune connexion ouverte au repos (`minimum-idle: 0`).
- Connexion à l'hôte direct de Neon, pas à son pooler PgBouncer : en mode transaction, celui-ci ne garantit pas la session dont Flyway a besoin.

**Alternative écartée pour l'instant.** Une machine virtuelle gratuite chez Oracle Cloud ferait tourner le Docker Compose complet sans aucune de ces limites, mais demande d'administrer un serveur (mises à jour, pare-feu, certificat HTTPS). C'est l'évolution prévue.

**Conséquences.** La première requête après un moment sans activité attend le réveil de la base, moins d'une seconde. Le stockage est limité à 1 Go, fichiers compris.
