# AGENTS.md : directives de collaboration (Hive)

Ce fichier s'adresse aux **agents IA** (Claude Code, Codex, Copilot…) **et aux humains** de l'equipe. Lisez-le en entier avant de modifier quoi que ce soit.

## 1. Contexte du projet

Hive est une plateforme d'actualites et de messagerie pour l'ecole, qui fonctionne **sans internet** sur le reseau local.

- **Client** : application Android en **Java** (package `com.example.hive`).
- **Serveur** : programme **Java** tournant sur un PC de l'ecole.
- **Communication** : sockets **TCP**, protocole defini dans `docs/protocol.md`.
- Seul le serveur peut avoir accès à internet (collecte du site de l'ecole). Le client n'en a jamais besoin.

Voir `README.md` pour les fonctionnalites et l'architecture.

## 2. Règle d'or : le contrat d'abord

`docs/protocol.md` est la **source de verite** entre le serveur et l'app.

1. **Ne jamais deviner** le format d'un message : le lire dans le contrat.
2. **Ne jamais modifier le contrat dans une PR de fonctionnalite.** Une modification du contrat est une PR separee, etiquetee `contract`.
3. Une PR `contract` doit mettre à jour **dans le même commit** : `docs/protocol.md`, les classes de `protocol/` et les exemples de `docs/examples/`.
4. Une PR `contract` est relue par **les deux** responsables (serveur et app) avant fusion.
5. Si le contrat est ambigu ou incomplet, **s'arrêter et poser la question**, ne pas improviser une variante locale.

## 3. Structure du depôt et proprietaires

| Dossier | Contenu | Proprietaire |
|---|---|---|
| `server/` | Serveur TCP, base de donnees, collecteur du site | Personne A (serveur) |
| `app/` | Application Android | Personne B (app) |
| `protocol/` | Classes de messages partagees, encodage des trames | A et B (relecture croisee) |
| `docs/` | Protocole, architecture, maquettes, exemples | Tous ; `docs/protocol.md` en PR `contract` |
| `tools/mock-server/` | Faux serveur pour developper l'app | Personne A |
| `tools/fake-client/` | Faux client pour tester le serveur | Personne B |
| `app/…/ui`, `server/…/feed`, `server/…/admin` | ecrans, fil d'actualites, collecteur, administration | Personne C |

(Remplacer A, B, C par les prenoms dès la phase 0.)

**Règle** : on ne modifie pas le dossier d'un autre proprietaire sans l'avoir prevenu. Une demande se fait par issue ou message, pas par modification directe, sauf pour un correctif trivial valide en relecture.

## 4. Travailler en parallèle sans se bloquer

- **Developpeur app** : developper contre `tools/mock-server` (qui renvoie les exemples de `docs/examples/`). Ne pas attendre le vrai serveur.
- **Developpeur serveur** : tester avec `tools/fake-client`. Ne pas attendre l'app.
- Quand le contrat manque d'un message dont vous avez besoin : ouvrir une PR `contract` **d'abord**, puis implementer.
- Toute fonctionnalite reseau est livree avec **ses exemples JSON** et un test qui les valide.

## 5. Flux de travail Git

- Branche principale : `main`, **protegee** (pas de push direct).
- Branche de travail : `type/zone-description`, par exemple `feat/server-auth-login`, `fix/app-reconnect`, `contract/add-poll-messages`, `docs/readme-install`.
- Commits courts, à l'imperatif, prefixes : `feat:`, `fix:`, `docs:`, `refactor:`, `test:`, `contract:`, `chore:`.
- Une PR = un sujet. Petite (idealement moins de 400 lignes modifiees).
- Une PR a **au moins une relecture** avant fusion ; le proprietaire du dossier concerne relit.
- `main` doit toujours **compiler** (serveur et app).
- Rebase sur `main` avant fusion ; pas de fusion avec des conflits non resolus.

## 6. Qualite et conventions de code (Java)

- Java 17 côte serveur. Côte Android, respecter le `minSdk` defini dans `app/build.gradle` (à fixer en phase 0).
- Noms en anglais dans le code (classes, methodes, variables). Messages d'interface et documentation en **français**.
- Une classe, une responsabilite. Pas de logique reseau dans les `Activity`/`Fragment` : passer par un `ConnectionManager` / depôt de donnees.
- **Aucune operation reseau ou disque sur le thread principal** Android.
- Ne jamais bloquer le serveur sur un client lent : une file d'envoi par connexion, delais d'expiration sur les lectures.
- Gestion d'erreurs explicite : toute reponse `ok: false` est traitee côte app avec un message clair pour l'utilisateur.
- Journaux utiles, **sans donnees sensibles** (jamais de mot de passe, de jeton ni de contenu de message en clair dans les logs).
- Pas de code mort ni de `TODO` sans issue associee.

## 7. Tests et definition de « termine »

Une tâche est terminee quand :

- [ ] Le code compile (serveur et app) et `main` n'est pas casse.
- [ ] Les messages reseau concernes sont conformes à `docs/protocol.md` (tests de contrat).
- [ ] Les cas d'erreur du contrat sont geres (au moins ceux listes au §8 du protocole concernant la fonctionnalite).
- [ ] La fonctionnalite a ete **essayee de bout en bout** (vrai serveur + vrai telephone, ou mock + vrai telephone).
- [ ] La documentation à jour (README, protocole, exemples) si le comportement a change.
- [ ] La PR a ete relue.

Tests minimum : encodage/decodage des trames, authentification, envoi/reception de message, reconnexion, transfert de fichier avec coupure.

## 8. Securite (à respecter par tous)

- **Aucun secret dans Git** : pas de mot de passe, de cle ou de fichier `.env` reel. Fournir `*.example`.
- Les mots de passe sont **haches** (bcrypt ou Argon2) ; jamais stockes ni journalises en clair.
- Le serveur **ne fait jamais confiance au client** : verifier le rôle et l'appartenance au groupe pour chaque requête.
- Valider toutes les entrees : tailles, types, longueurs, champs obligatoires.
- Fichiers reçus : renommes sur disque, type et taille verifies, jamais executes.
- Donnees personnelles des etudiants (liste importee) : hors du depôt, accès limite, jamais envoyees à un service externe.
- Les messages prives ne sont lisibles ni par l'administration ni par le conseil, sauf règle explicite ecrite dans la documentation.

## 9. Contraintes propres à Android

- Pas de push Firebase (pas d'internet) : la reception en arrière-plan repose sur un **service au premier plan** gardant la connexion TCP ouverte.
- Prevoir la reconnexion automatique et la gestion de l'optimisation batterie (ecran d'aide pour l'utilisateur).
- Tester sur **plusieurs marques** de telephones, pas seulement l'emulateur.
- Le cache local (Room) permet d'afficher l'historique sans connexion ; les messages ecrits hors connexion sont mis en file d'attente.

## 10. Directives specifiques aux agents IA

- **Lire** `README.md`, `docs/protocol.md` et ce fichier avant toute modification.
- **Rester dans le perimètre** de la tâche demandee ; ne pas refactorer ni renommer ailleurs sans demande.
- **Ne jamais modifier** `docs/protocol.md`, `protocol/` ni `docs/examples/` en dehors d'une tâche `contract` explicitement demandee.
- **Ne pas inventer** de messages, de champs ou de codes d'erreur : s'ils manquent, le signaler.
- Ne pas ajouter de dependance sans le justifier (taille de l'APK, licence, necessite). Preferer la bibliothèque standard.
- Proposer le plan **avant** un changement touchant plusieurs modules.
- Après modification, **compiler et lancer les tests** concernes, et indiquer ce qui a ete verifie.
- Dire clairement ce qui n'a **pas** pu être teste (par exemple : comportement sur un vrai telephone).
- Ne jamais committer de donnees reelles d'etudiants ni de secrets.
- Rediger les commentaires utiles et la documentation en français ; le code en anglais.

## 11. Communication dans l'equipe

- Un point rapide (15 min) deux fois par semaine : avancement, blocages, changements de contrat à prevoir.
- Les decisions techniques importantes sont notees dans `docs/decisions.md` (date, decision, raison).
- Les tâches vivent dans les **issues GitHub** (un tableau simple : À faire / En cours / En relecture / Termine).
- En cas de desaccord sur le contrat : decision à trois, notee dans `docs/decisions.md`.

## 12. Commandes utiles

> À completer au fil du developpement.

```bash
./gradlew :server:run          # lancer le serveur
./gradlew :server:test         # tests serveur
./gradlew :app:assembleDebug   # compiler l'app
./gradlew :app:testDebugUnitTest
./gradlew :tools:mock-server:run
```
