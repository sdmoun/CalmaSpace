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
