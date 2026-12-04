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
