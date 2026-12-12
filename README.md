# 🐝 Hive

**Plateforme d'actualites et de messagerie pour l'ecole, 100 % reseau local (sans internet).**

Hive centralise les annonces officielles, les discussions de classe et le partage de fichiers sur le reseau interne de l'ecole. L'etudiant ouvre l'application sur son telephone, se connecte avec son **matricule** et se retrouve automatiquement dans le groupe de sa salle.

> Projet d'ecole, developpe par une equipe de 3. Client : application Android (Java). Serveur : programme Java tournant sur un PC de l'ecole. Communication : sockets TCP.

---

## Sommaire

1. [Objectifs](#objectifs)
2. [Fonctionnalites](#fonctionnalites)
3. [Architecture](#architecture)
4. [Protocole TCP](#protocole-tcp)
5. [Stack technique](#stack-technique)
6. [Structure du depôt](#structure-du-depôt)
7. [Installation et lancement](#installation-et-lancement)
8. [Rôles et permissions](#rôles-et-permissions)
9. [Securite](#securite)
10. [Contraintes Android à connaître](#contraintes-android-à-connaître)
11. [Feuille de route](#feuille-de-route)
12. [equipe](#equipe)

---

## Objectifs

- Diffuser l'information officielle de l'ecole de façon fiable et rapide.
- Offrir une messagerie interne qui fonctionne **sans connexion internet**.
- Remplacer la dispersion actuelle (groupes WhatsApp multiples, affichages papier, infos ratees).
- Rester leger : une app Android simple et un serveur facile à lancer sur un PC.

## Fonctionnalites

### MVP (version 1)

| Domaine | Detail |
|---|---|
| **Authentification** | Connexion par matricule + mot de passe (activation au premier login). |
| **Groupes de salle automatiques** | À partir de la liste officielle (matricule → filière/salle), l'utilisateur est ajoute au groupe de sa salle ; les groupes sont crees automatiquement. |
| **Messagerie** | Discussions privees, groupes de salle, groupes crees par les utilisateurs. |
| **Pièces jointes** | Envoi de fichiers (images, PDF, documents), taille limitee et configurable. |
| **Messages vocaux** | Enregistrement et lecture integres. |
| **Fil d'actualites** | Publie par l'administration ou le conseil des etudiants ; ciblable (ecole, filière, salle). |
| **Flux du site de l'ecole** | Recuperation periodique des articles du site officiel par le serveur, mis en cache (lecture possible sans internet). |
| **Notifications** | Notifications locales + compteurs de non lus. |

### Idees d'extension

- Annonces **epinglees** et **urgentes** (alerte forte).
- **Accuses de lecture** sur les annonces (statistiques pour l'administration).
- **Canaux par matière** avec depôt de supports de cours et d'anciens sujets.
- **Sondages** (election de delegues, choix de dates).
- **Emploi du temps** et calendrier d'evenements avec rappels.
- **Boîte à suggestions** anonyme vers le conseil des etudiants.
- **Objets trouves / perdus**.
- **Recherche** dans les messages et fichiers.
- **Moderation** : signalement, masquage, journal d'audit.
- **Panneau d'administration** : import CSV des etudiants, rôles, statistiques, sauvegarde.

## Architecture

```
┌──────────────────────┐                              ┌───────────────────────────────┐
│ Application Android  │      Wi-Fi de l'ecole        │        Serveur Hive (Java)    │
│       (Java)         │ ◄──────── TCP ─────────────► │     tourne sur un PC de l'ecole│
│                      │   connexion persistante      │                               │
│  Cache local (Room)  │                              │  Gestion des connexions TCP   │
│  Service de fond     │                              │  Base de donnees (SQLite)     │
└──────────────────────┘                              │  Stockage fichiers / vocaux   │
                                                      │  Collecteur du site de l'ecole│
                                                      └───────────────┬───────────────┘
                                                                      │ (si internet dispo,
                                                                      │  uniquement le serveur)
                                                                      ▼
                                                              Site web de l'ecole
```

Points cles :

- **Un serveur central** sur le reseau de l'ecole ; les telephones ne parlent qu'à lui.
- Chaque telephone garde une **connexion TCP persistante** : le serveur pousse les messages et annonces en temps reel.
- **Flux du site de l'ecole** : seul le serveur a besoin d'internet. Il recupère les articles à intervalle regulier et les met en cache. Sans internet, les derniers articles restent disponibles.
- **Decouverte du serveur** : diffusion UDP sur le reseau local (ou NSD/mDNS), avec saisie manuelle de l'adresse IP en secours.

## Protocole TCP

Le protocole est **defini et documente en premier** (dossier `docs/protocol.md`), car il est le contrat entre le serveur et l'app.

**Trame** : `[longueur : 4 octets][type : 1 octet][charge utile]`

| Type | Usage |
|---|---|
| `JSON` | Commandes et evenements (login, message, annonce, creation de groupe…). |
| `FILE_CHUNK` | Morceaux binaires de fichier ou de vocal (ex. 32 Ko), avec identifiant de transfert. |
| `PING / PONG` | Maintien de la connexion et detection de coupure. |

Exemple de message JSON :

```json
{ "type": "SEND_MESSAGE", "id": "c-1042", "groupId": 12, "kind": "TEXT", "body": "Cours à 10h salle B2" }
```

Principes :

- Chaque requête porte un `id` ; le serveur repond avec le même `id` (accuse de reception).
- Les messages envoyes hors connexion sont mis en file d'attente côte app et renvoyes à la reconnexion (sans doublon grâce à l'`id`).
- Les fichiers sont envoyes en morceaux ; le transfert peut reprendre après une coupure.
- À la reconnexion, l'app envoie le dernier identifiant reçu et le serveur renvoie ce qui manque.
- Version du protocole dans le message de connexion, pour refuser proprement les anciennes apps.

## Stack technique

| Couche | Choix |
|---|---|
| App Android | **Java**, Android Studio (package `com.example.hive`), Room pour le cache local |
| Serveur | **Java 17+**, sockets TCP (`java.net` ou NIO/Netty), Gradle ou Maven |
| JSON | Gson ou Jackson |
| Base de donnees | **SQLite** (JDBC) pour demarrer |
| Fichiers / vocaux | Disque du serveur, metadonnees en base |
| Vocaux | `MediaRecorder` (AAC / m4a) côte Android |
| Collecte du site | Tâche planifiee (RSS si disponible, sinon Jsoup) |
| Code partage | Module Java `protocol` (classes de messages) utilise par l'app et le serveur |

## Structure du depôt

```
hive/
├── app/               # Application Android (Java)
├── server/            # Serveur Java (TCP, base de donnees, collecteur)
├── protocol/          # Classes de messages et constantes partagees
├── tools/             # mock-server (pour l'app) et fake-client (pour le serveur)
├── docs/              # protocol.md (contrat), exemples JSON, decisions, maquettes
├── AGENTS.md          # Directives de collaboration (humains et agents IA)
├── scripts/           # Import CSV, donnees de test, sauvegarde
└── README.md
```

## Installation et lancement

> À completer au fil du developpement.

### Serveur (PC de l'ecole)

Prerequis : Java 17+.

```bash
git clone <url-du-depot> hive && cd hive
./gradlew :server:run
# ou : java -jar server/build/libs/hive-server.jar
```

Configuration (`server/config.properties`) : port TCP, dossier de stockage, taille max des fichiers, URL du site de l'ecole.

Import des etudiants :

```bash
./gradlew :server:importStudents --args="data/etudiants.csv"
```

Format du CSV :

```csv
matricule,nom,prenom,filiere,niveau,salle
21A001,NGONO,Marie,ITT,L2,ITT2-IR
```

### Application Android

1. Ouvrir **le dossier `app/`** dans Android Studio (la racine Gradle du client).
2. Lancer sur un telephone ou un emulateur connecte au même reseau que le serveur.
3. Au premier lancement, l'app cherche le serveur en UDP sur le port `5051` ; si la recherche echoue, saisir manuellement l'adresse IP de l'ecole et le port TCP `5050` (ex. `192.168.1.10:5050`).
4. Le telephone doit pouvoir joindre le PC : même Wi-Fi, et pare-feu autorisant les ports TCP `5050` et UDP `5051` sur le PC serveur.

> Le client Android utilise le module `protocol/` partage (trames `[longueur][type][payload]`, enveloppes JSON, codes d'erreur). Aucune donnee d'etudiant reelle n'est embarquee dans l'app : le parcours d'activation utilise des comptes fictifs importes côte serveur.

## Rôles et permissions

| Rôle | Droits principaux |
|---|---|
| **etudiant** | Messagerie, groupes, lecture du fil, fichiers et vocaux. |
| **Delegue** | etudiant + publier dans le groupe de sa salle, epingler des messages. |
| **Conseil des etudiants** | Annonces ciblees, sondages, boîte à suggestions. |
| **Administration** | Annonces officielles/urgentes, gestion des utilisateurs et salles, moderation. |
| **Super-admin (technique)** | Configuration serveur, import, sauvegardes, journaux. |

## Securite

- Mots de passe haches (bcrypt ou Argon2), changement obligatoire au premier login.
- Option TLS (`SSLSocket`) avec certificat de l'ecole ; au minimum, aucun mot de passe en clair sur le reseau.
- Jetons de session, limitation des tentatives de connexion.
- Validation des fichiers (type, taille), noms de fichiers assainis.
- Journal d'audit des actions d'administration et de moderation.
- Sauvegarde regulière de la base et du dossier de fichiers.

## Contraintes Android à connaître

- **Pas de notifications push classiques** (FCM necessite internet). Hive utilise un **service au premier plan** qui garde la connexion TCP ouverte, avec une notification discrète permanente.
- Beaucoup de telephones (Xiaomi, Tecno, Infinix, etc.) **tuent les services en arrière-plan** : prevoir un ecran d'aide pour desactiver l'optimisation de batterie pour Hive.
- La connexion TCP doit **se retablir automatiquement** après une coupure Wi-Fi ou un changement de reseau.
- Certains Wi-Fi isolent les appareils entre eux (« client isolation ») : le serveur doit être joignable depuis le reseau des etudiants. À tester tôt avec l'administration reseau.

## Feuille de route

- [ ] **Phase 0** : cadrage, maquettes, protocole TCP ecrit, depôt GitHub
- [ ] **Phase 1** : serveur (connexions, auth par matricule, import CSV, salles) + ecran de login
- [ ] **Phase 2** : messagerie temps reel (prive, groupes, groupes de salle auto, reconnexion)
- [ ] **Phase 3** : fichiers et messages vocaux
- [ ] **Phase 4** : fil d'actualites + collecte du site de l'ecole
- [ ] **Phase 5** : administration, rôles, moderation
- [ ] **Phase 6** : service de fond, notifications, recherche, mode hors ligne
- [ ] **Phase 7** : tests sur le vrai reseau, documentation, demo, soutenance

## equipe

| Nom | Rôle |
|---|---|
| TIBALE ASSER | Serveur / protocole |
| HINMAKA NYEYAMBE | Application Android (messagerie, service de fond) |
| BACHIROU OUMAROU| UI/UX, fil d'actualites, collecteur, administration, documentation |
