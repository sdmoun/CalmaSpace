# CalmaSpace — Gestion de salles

Application full-stack de réservation et de gestion de salles de travail (Spring Boot 4 + React / Vite).

## Lancer l'application

### Backend (`CalmaSpace/backend`)
Prérequis : **Java 21** (un JDK 17 échoue avec `release version 21 not supported`), MySQL en cours d'exécution sur `localhost:3306` (base `gestionsalles` créée automatiquement).

```powershell
cd CalmaSpace\backend
# Si votre utilisateur MySQL root possède un mot de passe :
$env:DB_PASSWORD="votre_mot_de_passe"
.\mvnw.cmd spring-boot:run
```

Le backend démarre sur `http://localhost:8081`.

### Réinitialisation du mot de passe (US2.4)
En développement, l'application envoie les emails à **MailHog**. MailHog intercepte les messages et ne les transfère pas vers Gmail. Démarre MailHog avec SMTP sur `localhost:1025` et son interface web sur `localhost:8025`. Si tu l'utilises via Docker :

```powershell
docker run -d --name mailhog -p 1025:1025 -p 8025:8025 mailhog/mailhog
```

Puis lance le backend normalement. Ouvre `http://localhost:8025` pour consulter le message et cliquer sur le lien. Le destinataire affiché est l'email du compte CalmaSpace, mais la boîte de réception de test est MailHog. Le lien expire après 30 minutes et ne peut être utilisé qu'une fois.

### Frontend (`CalmaSpace/frontend`)
```powershell
cd CalmaSpace\frontend
npm install
npm run dev
```

Le frontend démarre sur `http://localhost:5173`.

### Si le port 8081 est déjà utilisé
```powershell
# Backend : Spring Boot lit la variable SERVER_PORT
$env:SERVER_PORT="8090"
.\mvnw.cmd spring-boot:run
```
Côté frontend, copier `frontend/.env.example` en `frontend/.env.local` (non commité), mettre `VITE_API_URL=http://localhost:8090/api` puis relancer `npm run dev`.

## Comptes de démonstration (`DataSeeder`)
Mot de passe commun : `Password123!`

- **Client** : `client@calmaspace.com`
- **Agent de suivi** : `suivi@calmaspace.com`
- **Agent de paiement** : `paiement@calmaspace.com`
- **Gérant** : `gerant@calmaspace.com`

## Lancer les tests

### Backend (JUnit + H2 en mémoire)
```powershell
cd CalmaSpace\backend
# Si plusieurs JDK sont installés, pointer JAVA_HOME vers le JDK 21, par exemple :
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
.\mvnw.cmd test
```

### Frontend (Vitest + Testing Library)
```powershell
cd CalmaSpace\frontend
npm test
```

## API — Mes réservations (US5.6)

### `GET /api/reservations/me`
- **Rôle requis** : `CLIENT` (authentification JWT requise).
- **Description** : Retourne les réservations du client authentifié uniquement, séparées en `aVenir` (tri chronologique croissant) et `passees` (tri chronologique décroissant).
- **Réponse `200 OK`** :
```json
{
  "aVenir": [
    {
      "id": 1,
      "salleId": 4,
      "salleNom": "Salle Horizon",
      "typeSalle": "Salle de réunion",
      "date": "2026-12-10",
      "heureDebut": "14:00:00",
      "heureFin": "16:00:00",
      "nature": "REUNION",
      "libelleNature": "Réunion",
      "payee": false
    }
  ],
  "passees": []
}
```
- **Erreurs** : `401 Unauthorized` si non authentifié, `403 Forbidden` si le rôle n'est pas `CLIENT`.

## API — Création / modification & durée maximale (US5.5)

### Paramètre configurable
- `app.reservation.duree-max-minutes=120` dans `application.properties` (2 heures par défaut).

### Règle métier (`ReservationValidator`)
Appliquée côté serveur sur **tous** les parcours de création et modification (client et agent de suivi) :
- `heureFin <= heureDebut` → `400 Bad Request` (`"L'heure de fin doit être postérieure à l'heure de début."`).
- `durée > dureeMaxMinutes` → `400 Bad Request` (`"La durée maximale d'une réservation est de 2 h."`, ou en minutes selon la config).
- `durée == dureeMaxMinutes` → acceptée.

### Endpoints
- `POST /api/reservations` & `PUT /api/reservations/{id}` (`CLIENT`)
- `POST /api/suivi/reservations` & `PUT /api/suivi/reservations/{id}` (`AGENT_SUIVI`, `GERANT`)

## API — Ajouter une salle (US3.1)

### `GET /api/salles/referentiel`
- **Rôle requis** : `GERANT`.
- Types de salles et liste fermée des équipements, définis une seule fois dans les enums `TypeSalle` et `Equipement`.
- **Réponse `200 OK`** : `{"types":[{"code":"BOX_INDIVIDUEL","libelle":"Box individuel"}, ...], "equipements":["Écran", ...]}`

### `POST /api/salles`
- **Rôle requis** : `GERANT` (formulaire : page `/salles/nouvelle`).
- **Corps** : `{"nom":"Salle Atlas","type":"SALLE_DE_FORMATION","capacite":15,"equipements":["Vidéoprojecteur","Micro"]}`
- **Réponse `201 Created`** + en-tête `Location: /api/salles/{id}` : la salle créée, active, donc immédiatement proposée à la réservation.
- **Erreurs** :
  - `400` `{"error":"Validation echouee","fields":{"capacite":"..."}}` : nom vide (ou uniquement des espaces) ou de plus de 100 caractères, type absent ou inconnu, capacité absente / non entière (`2.5`, `"abc"`) / inférieure ou égale à 0, équipement hors liste.
  - `409` `{"error":"Une salle porte déjà ce nom : ..."}` : nom déjà utilisé, **sans tenir compte de la casse ni des espaces superflus** (« Salle A » = « salle a » = « Salle   A »). Règle garantie en base par l'index unique sur `salle.nom_normalise`.
  - `401` non connecté, `403` rôle autre que `GERANT`.

## API — Réservation de groupe & planning (US5.4)

### Règle métier (`ReservationValidator.validerNombrePersonnes`)
- Le nombre de participants (`nombrePersonnes`) est un **entier ≥ 1** : `0`, `-3`, `2.5` ou `"cinq"` → `400` avec `fields.nombrePersonnes`.
  Les décimaux sont refusés grâce à `spring.jackson.deserialization.accept-float-as-int=false` (sinon Jackson tronquerait `2.5` en `2`).
- Le nombre ne doit pas dépasser la **capacité de la salle** (égalité acceptée), sinon `400` :
  `"Le nombre de participants (9) dépasse la capacité de la salle Salle Horizon : 8 personnes maximum."`
- Contrôle appliqué côté serveur à la création **et** à la modification, pour le client comme pour l'agent de suivi.
- `nombrePersonnes` est renvoyé dans chaque réservation (`POST`/`PUT /api/reservations`, `GET /api/reservations/me`).

### `GET /api/suivi/reservations?date=AAAA-MM-JJ`
- **Rôles** : `AGENT_SUIVI`, `GERANT`. Sans `date` → aujourd'hui.
- Réservations non annulées de la journée, triées par salle puis par heure de début :
```json
[
  {
    "id": 7, "salleId": 4, "salleNom": "Salle Horizon", "salleCapacite": 8,
    "date": "2026-12-03", "heureDebut": "14:00:00", "heureFin": "16:00:00",
    "nature": "FORMATION_GROUPE", "libelleNature": "Formation de groupe",
    "nombrePersonnes": 6, "client": "Sami Ben Ali"
  }
]
```

## Règle — Type de salle / type de réservation

Appliquée côté serveur (`ReservationValidator.validerTypeSalle`) à la création **et** à la modification, pour le client comme pour l'agent de suivi. Fixée dans le code (table `SALLES_AUTORISEES`).

| Type de réservation | Box individuel | Salle de groupe | Salle de réunion | Salle de formation |
|---|:-:|:-:|:-:|:-:|
| Révision personnelle | ✅ | ✅ | ❌ | ❌ |
| Tâche personnelle | ✅ | ✅ | ❌ | ❌ |
| Réunion | ❌ | ✅ | ✅ | ❌ |
| Formation de groupe | ❌ | ✅ | ❌ | ✅ |

- Combinaison interdite → `400` : `"Une réservation « Formation de groupe » n'est pas possible dans la salle Box Alpha (Box individuel). Choisissez une salle de type « Salle de groupe » ou « Salle de formation »."`
- Côté formulaire (page d'une salle), seuls les types possibles pour cette salle sont proposés.

## API — Modification d'une réservation par le client (US5.9 / GDS-448)

### `PUT /api/reservations/{id}`
- **Rôle requis** : `CLIENT`. Interface : page « Mes réservations » → bouton **Modifier** (onglet « À venir »).
- **Corps** : `{"salleId":4,"date":"2030-01-15","heureDebut":"14:00","heureFin":"15:00","nombrePersonnes":3,"nature":"REUNION"}` (la salle peut changer).
- **Règles** (côté serveur) :
  - CA1 : uniquement ses propres réservations, sinon `403`.
  - CA2 : mêmes règles qu'à la création : horaires d'ouverture, durée max, chevauchement + battement (`409`), capacité, type de salle.
  - CA3 : la réservation n'entre pas en conflit avec sa propre ancienne version.
  - CA4 : en cas de refus, la réservation reste inchangée.
  - CA5 : une réservation **déjà payée** ou **déjà commencée / passée** n'est plus modifiable (`400`).

## API — Modification d'une réservation par l'agent de suivi (US5.10 / GDS-449)

### `PUT /api/suivi/reservations/{id}`
- **Rôles autorisés** : `AGENT_SUIVI`, `GERANT` (un client reçoit `403`). Interface : page « Suivi » → bouton **Modifier** sur chaque ligne du planning.
- **Corps** : `{"clientEmail":"sami@test.com","salleId":5,"date":"2030-01-15","heureDebut":"09:00","heureFin":"10:00","nombrePersonnes":3,"nature":"FORMATION_GROUPE"}`.
- **Règles** : CA2 mêmes règles qu'à la création (horaires d'ouverture, durée max, chevauchement + battement `409`, capacité, type de salle) ; CA3 en cas de refus la réservation reste inchangée.
- Une réservation **déjà payée** ou **déjà commencée / passée** n'est plus modifiable (`400`), comme pour le client ; le planning n'affiche alors pas le bouton « Modifier ».
- Le planning (`GET /api/suivi/reservations`) renvoie désormais aussi `clientEmail`, `typeSalle` et `payee`.

## API — Prix de la réservation avant confirmation (US6.2 / GDS-176)

### `GET /api/reservations/estimation-prix?salleId=4&heureDebut=09:00&heureFin=10:30`
- **Rôle requis** : `CLIENT`. Interface : encadré « Prix estimé » dans le formulaire de réservation (création et modification), mis à jour quand la salle ou les horaires changent.
- **Réponse** : `{"salleId":4,"typeSalle":"Salle de réunion","dureeMinutes":90,"tarifHoraire":30.000,"tarifJournalier":180.000,"prix":45.000,"plafondJournalierApplique":false}`
- **Règle de calcul** (`CalculateurPrix`, utilisée aussi pour le prix des réservations enregistrées et le montant du paiement) :
  prix = tarif horaire × durée (au prorata des minutes, arrondi au millime), **plafonné au tarif journalier** du type de salle.
- **Erreurs** : fin ≤ début → `400` ; aucun tarif pour ce type de salle → `404` (jamais de faux « 0 DT ») ; salle inconnue ou désactivée → `404`.

## API — Historique des paiements et reçus du client (US6.6 / GDS-202)

Interface : menu client → **Mes paiements** (`/mes-paiements`). Toutes ces routes sont réservées au rôle `CLIENT` et ne concernent que le client connecté (aucun identifiant de client dans l'URL).

| Route | Rôle |
|---|---|
| `GET /api/reservations/me/paiements` | `{totalPaye, lignes}` : réservations non payées (sans reçu, avec le prix à payer), puis paiements du plus récent au plus ancien (n° de reçu, date, montant, mode) |
| `GET /api/reservations/me/recus/{id}` | Un reçu du client (affichage / impression). Reçu d'un autre client → `403`, inconnu → `404` |
| `GET /api/reservations/me/recus/{id}/pdf` | Le même reçu en **PDF** (`recu-REC-....pdf`), généré avec **OpenPDF** |
