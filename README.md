# CalmaSpace — Gestion de salles

Application full-stack de réservation et de gestion de salles de travail (Spring Boot 4 + React / Vite).

## Lancer l'application

### Backend (`CalmaSpace/backend`)
Prérequis : Java 21, MySQL en cours d'exécution sur `localhost:3306` (base `gestionsalles` créée automatiquement).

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
