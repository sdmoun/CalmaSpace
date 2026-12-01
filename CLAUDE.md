# CLAUDE.md — Calma WorkSpace (Projet Scrum, ISIMS D-IINFO S1 2026-2027)

## 0. How to work with me (read first)

- I am a student and I am **learning**. Before writing any code, **explain what you are going to do and why** (the approach, the files involved, the key concepts). Then write the code.
- Work **one User Story at a time**. Do not implement features from a later sprint unless I ask.
- **Scope of AI use (course rule):** AI is allowed **only for code generation**. Do **not** write the project report, the Product Backlog, the Sprint Backlog, user stories, or UML diagrams for me. If I ask for those, remind me of this rule.
- When something in the requirements is unclear (e.g., exact prices, max duration), **ask me** or make it a **configurable value**, never a hard-coded guess.
- Keep code simple and readable, and add comments where a beginner would get stuck.

## 1. Product context

**Calma WorkSpace** is a shared work and study center. It hosts university students, high-school students, developers and entrepreneurs who rent rooms to study, work alone or in a group, hold meetings, or attend group training sessions.

Staff:
- **Gérant (Manager)**: configures rooms and manages the center.
- **Agent de suivi (Front-desk agent)**: reception and the daily schedule.
- **Agent de paiement (Payment agent)**: records payments.

**Goal:** a web application to:
1. book a room suited to the type of booking (individual or multi-person; personal revision, personal task, meeting, group training),
2. calculate and record the payment (per hour or per day; monthly subscription is an optional extension),
3. track room occupancy.

The UI language is **French**.

## 2. Actors & roles

| Role | Main permissions |
|---|---|
| Client (étudiant, élève du secondaire, développeur, entrepreneur) | Register, log in, manage profile, search availability, book rooms (alone or in group) |
| Gérant | Everything + create/edit/delete rooms (capacity, type, equipment), configure booking rules and prices |
| Agent de suivi | View the daily schedule (planning du jour), view bookings |
| Agent de paiement | View the amount due for a booking, record payment, issue receipt |

Use **role-based access control**: each route/page checks the user's role.

## 3. Tech stack

> ⚠️ The course does not impose a stack. **Edit this section with what my team chose** before starting.

- Backend: _[to fill — e.g. Node.js/Express, Spring Boot, Django…]_
- Frontend: _[to fill]_
- Database: _[to fill]_
- Tests (required by the course, pick the one matching the stack): **JUnit** (Java), **pytest** (Python) or **Jest** (JS/TS)
- Project management (done by humans, not you): Trello, Jira or GitHub Projects

## 4. Definition of Done (from the course — mandatory)

A feature is **done** only if:
1. its code has been **reviewed by a peer** (one teammate),
2. its **tests pass**,
3. its **acceptance criteria are validated**,
4. it **runs in a test environment**.

So for every feature you write: also write **unit tests**, and tell me how to run the app and the tests.

## 5. Scope by increment (Sprints)

Project length: **6 weeks**, **3 increments**.

### Increment 1 — Accounts, rooms, availability
- Account creation and profiles for each client type: étudiant, élève du secondaire, développeur, entrepreneur.
- **Secure authentication** (hashed passwords, never stored in plain text; sessions or JWT; role-based authorization).
- **Room configuration by the manager**: name, **capacity**, **type**, **equipment** (e.g., projector, whiteboard, screens…).
- **Availability search** by **date**, **time slot** and **number of people**.

### Increment 2 — Booking with rules
- Book a room **alone or as a group**, depending on the booking type:
  - révision personnelle, tâche personnelle, réunion, formation de groupe.
- Business rules to enforce (on the **backend**, not only the UI):
  - **No overlapping bookings** on the same room.
  - **Capacity respected**: number of people ≤ room capacity.
  - **Maximum duration** of a booking (configurable value).
  - **Buffer time (temps de battement)** between two bookings of the same room (configurable value).
  - The room type must match the booking type (e.g., an individual room cannot host a group training).

### Increment 3 — Payment & daily schedule
- **Price calculation** per **hour** or per **day** (rates configurable by the manager, possibly per room type).
- **Payment agent** records the payment and **issues a receipt** (printable / downloadable).
- **Front-desk agent** sees the **daily schedule**: all bookings of the day per room.

### Optional extensions (bonus — only after the 3 increments work)
- Monthly subscription
- Parental authorization for minors (élèves du secondaire)
- Booking cancellation
- Notifications
- Attendance tracking
- Dashboard (statistics on occupancy, revenue…)

## 6. Suggested data model (starting point — adapt it)

- `User` (id, nom, prénom, email, passwordHash, role, clientType, dateNaissance?)
- `Room` (id, nom, capacité, type, équipements[])
- `Booking` (id, roomId, userId, type, nbPersonnes, début, fin, statut)
- `BookingParticipant` (bookingId, userId), for group bookings
- `Payment` (id, bookingId, montant, mode: heure/journée, date, agentId)
- `Receipt` (id, paymentId, numéro, date)
- `Settings` (duréeMax, tempsBattement, tarifs…)

## 7. Testing expectations

- **Unit tests** for every business rule, especially: overlap detection, capacity check, max duration, buffer time, price calculation.
- Test edge cases: a booking ending exactly when another starts (with and without buffer), capacity exactly equal, duration exactly at the max.
- Keep the acceptance criteria of each User Story in mind; I will give them to you with each story.

## 8. Conventions

- Git: one branch per User Story (`feature/US-xx-short-name`), small commits with clear messages, pull request reviewed by a teammate before merge.
- Keep a `README.md` with: how to install, run the app, run the tests, and default test accounts for each role.
- Never commit secrets (`.env` must be in `.gitignore`).