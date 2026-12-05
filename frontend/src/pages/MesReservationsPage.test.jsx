import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import MesReservationsPage from "./MesReservationsPage";
import { estModifiable } from "../utils/reservations";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), put: vi.fn(), patch: vi.fn() } };
});

describe("MesReservationsPage", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-client-test",
      role: "CLIENT",
      nom: "Dupont",
      prenom: "Jean",
      email: "client@calmaspace.com",
    }));
    vi.clearAllMocks();
  });

  it("affiche les réservations à venir puis permet de basculer vers les passées", async () => {
    const user = userEvent.setup();
    apiClient.get.mockResolvedValue({
      data: {
        aVenir: [
          {
            id: 1,
            salleId: 4,
            salleNom: "Salle Horizon",
            date: "2026-12-10",
            heureDebut: "14:00:00",
            heureFin: "16:00:00",
            nature: "REUNION",
            libelleNature: "Réunion",
            nombrePersonnes: 7,
            payee: false,
          },
        ],
        passees: [
          {
            id: 2,
            salleId: 3,
            salleNom: "Salle Milo",
            date: "2026-11-28",
            heureDebut: "10:00:00",
            heureFin: "12:00:00",
            nature: "FORMATION_GROUPE",
            libelleNature: "Formation de groupe",
            payee: true,
          },
        ],
      },
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <MesReservationsPage />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText("Salle Horizon")).toBeInTheDocument();
    expect(screen.getByText("10/12/2026")).toBeInTheDocument();
    expect(screen.getByText("14:00 - 16:00")).toBeInTheDocument();
    expect(screen.getByText("Réunion")).toBeInTheDocument();
    expect(screen.getByText("Non payée")).toBeInTheDocument();
    // US5.4 CA4 : le nombre de participants est visible
    expect(screen.getByRole("columnheader", { name: "Participants" })).toBeInTheDocument();
    expect(screen.getByText("7")).toBeInTheDocument();

    await user.click(screen.getByRole("tab", { name: /Passées/ }));

    expect(screen.getByText("Salle Milo")).toBeInTheDocument();
    expect(screen.getByText("28/11/2026")).toBeInTheDocument();
    expect(screen.getByText("10:00 - 12:00")).toBeInTheDocument();
    expect(screen.getByText("Formation de groupe")).toBeInTheDocument();
    expect(screen.getByText("Payée")).toBeInTheDocument();
  });

  // ---------- US6.1 CA4 : le tarif figé à la création est affiché, pas recalculé ----------

  it("affiche le tarif appliqué à la création d'une réservation", async () => {
    apiClient.get.mockResolvedValue({
      data: {
        aVenir: [
          {
            id: 1,
            salleId: 4,
            salleNom: "Salle Horizon",
            date: "2026-12-10",
            heureDebut: "14:00:00",
            heureFin: "16:00:00",
            nature: "REUNION",
            libelleNature: "Réunion",
            nombrePersonnes: 7,
            payee: false,
            tarifHoraireApplique: 10,
            tarifJournalierApplique: 60,
          },
        ],
        passees: [],
      },
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <MesReservationsPage />
        </AuthProvider>
      </MemoryRouter>
    );

    const ligne = (await screen.findByText("Salle Horizon")).closest("tr");
    expect(within(ligne).getByText("10 DT/h – 60 DT/jour")).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Tarif appliqué" })).toBeInTheDocument();
  });

  it("affiche un tiret quand la réservation n'a pas de tarif figé (données antérieures à US6.1)", async () => {
    apiClient.get.mockResolvedValue({
      data: {
        aVenir: [
          {
            id: 1, salleId: 4, salleNom: "Salle Horizon", typeSalle: "Salle de réunion", date: "2026-12-10",
            heureDebut: "14:00:00", heureFin: "16:00:00", nature: "REUNION",
            libelleNature: "Réunion", nombrePersonnes: 7, payee: false,
          },
        ],
        passees: [],
      },
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <MesReservationsPage />
        </AuthProvider>
      </MemoryRouter>
    );

    const ligne = (await screen.findByText("Salle Horizon")).closest("tr");
    // Colonne « Tarif appliqué » : 6e cellule (Type, Date, Créneau, Nature, Participants, Tarif...)
    expect(within(ligne).getAllByRole("cell")[5]).toHaveTextContent("-");
  });

  it("affiche un message clair quand le client n'a aucune réservation", async () => {
    apiClient.get.mockResolvedValue({ data: { aVenir: [], passees: [] } });

    render(
      <MemoryRouter>
        <AuthProvider>
          <MesReservationsPage />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText("Vous n'avez aucune réservation.")).toBeInTheDocument();
  });

  it("affiche un message d'erreur si le chargement échoue", async () => {
    apiClient.get.mockRejectedValue({
      response: { data: { error: "Erreur serveur." } },
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <MesReservationsPage />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByRole("alert")).toHaveTextContent("Erreur serveur.");
  });

  // ---------- US5.9 (GDS-448) : modifier une réservation ----------

  // Dates lointaines pour que les tests ne deviennent pas « passés » avec le temps
  const aVenirNonPayee = {
    id: 1, salleId: 4, salleNom: "Salle Horizon", typeSalle: "Salle de réunion", date: "2030-01-15",
    heureDebut: "14:00:00", heureFin: "16:00:00", nature: "REUNION",
    libelleNature: "Réunion", nombrePersonnes: 3, payee: false, prix: 50,
  };
  const aVenirPayee = { ...aVenirNonPayee, id: 2, salleNom: "Salle Zen", typeSalle: "Box individuel", payee: true };
  const sallesActives = [
    { id: 4, nom: "Salle Horizon", type: "Salle de réunion", capacite: 8, equipements: [] },
    { id: 5, nom: "Box Solo", type: "Box individuel", capacite: 1, equipements: [] },
  ];

  function simulerApi() {
    apiClient.get.mockImplementation((url) => {
      if (url === "/salles/actives") return Promise.resolve({ data: sallesActives });
      // US6.2 : le formulaire de modification affiche aussi le prix estimé
      if (url === "/reservations/estimation-prix") {
        return Promise.resolve({ data: {
          salleId: 4, typeSalle: "Salle de réunion", dureeMinutes: 120,
          tarifHoraire: 25, tarifJournalier: 150, prix: 50, plafondJournalierApplique: false,
        } });
      }
      return Promise.resolve({ data: { aVenir: [aVenirNonPayee, aVenirPayee], passees: [] } });
    });
  }

  function afficher() {
    render(
      <MemoryRouter>
        <AuthProvider>
          <MesReservationsPage />
        </AuthProvider>
      </MemoryRouter>
    );
  }

  it("propose « Modifier » seulement pour les réservations à venir non payées (CA5)", async () => {
    simulerApi();
    afficher();

    expect(await screen.findAllByRole("button", { name: /Modifier la réservation/ })).toHaveLength(1);
    expect(screen.getByRole("button", { name: /Modifier la réservation Salle Horizon/ })).toBeInTheDocument();
    expect(screen.getByText("Payée : non modifiable")).toBeInTheDocument();
  });

  it("ouvre le formulaire pré-rempli, envoie un PUT puis affiche le succès et recharge la liste", async () => {
    const user = userEvent.setup();
    simulerApi();
    apiClient.put.mockResolvedValue({ data: { ...aVenirNonPayee, heureFin: "15:00:00" } });
    afficher();

    await user.click(await screen.findByRole("button", { name: /Modifier la réservation Salle Horizon/ }));

    // Formulaire pré-rempli avec la réservation actuelle
    expect(await screen.findByRole("heading", { name: "Modifier la réservation" })).toBeInTheDocument();
    // US6.2 CA1 : le prix est aussi affiché en modification
    expect(await screen.findByText("Prix estimé : 50 DT")).toBeInTheDocument();
    expect(screen.getByLabelText("Salle")).toHaveValue("4");
    expect(screen.getByLabelText("Date")).toHaveValue("2030-01-15");
    expect(screen.getByLabelText("Heure de début")).toHaveValue("14:00");
    expect(screen.getByLabelText("Nombre de participants")).toHaveValue(3);
    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("REUNION");

    // Le client raccourcit le créneau
    await user.clear(screen.getByLabelText("Heure de fin"));
    await user.type(screen.getByLabelText("Heure de fin"), "15:00");
    await user.click(screen.getByRole("button", { name: "Enregistrer les modifications" }));

    expect(apiClient.put).toHaveBeenCalledWith("/reservations/1", {
      salleId: 4, date: "2030-01-15", heureDebut: "14:00", heureFin: "15:00",
      nombrePersonnes: 3, nature: "REUNION",
    });
    expect(await screen.findByText("Votre réservation a bien été modifiée.")).toHaveClass("success");
    // La liste est rechargée après la modification (1er chargement + rechargement)
    const appelsListe = apiClient.get.mock.calls.filter(([url]) => url === "/reservations/me");
    expect(appelsListe).toHaveLength(2);
  });

  it("affiche le refus du serveur sans fermer le formulaire (CA4)", async () => {
    const user = userEvent.setup();
    simulerApi();
    apiClient.put.mockRejectedValue({
      response: { status: 409, data: { error: "La salle Salle Horizon est déjà réservée de 14:00 à 16:00." } },
    });
    afficher();

    await user.click(await screen.findByRole("button", { name: /Modifier la réservation Salle Horizon/ }));
    await user.click(await screen.findByRole("button", { name: "Enregistrer les modifications" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("déjà réservée");
    expect(screen.getByRole("heading", { name: "Modifier la réservation" })).toBeInTheDocument();
    expect(screen.queryByText(/bien été modifiée/)).not.toBeInTheDocument();
  });

  it("estModifiable : refuse une réservation payée ou déjà commencée", () => {
    const maintenant = new Date("2030-01-15T14:30:00");
    expect(estModifiable({ ...aVenirNonPayee, date: "2030-01-16" }, maintenant)).toBe(true);
    expect(estModifiable({ ...aVenirNonPayee, date: "2030-01-16", payee: true }, maintenant)).toBe(false);
    // Commencée à 14:00, il est 14:30
    expect(estModifiable(aVenirNonPayee, maintenant)).toBe(false);
  });

  // ---------- Annulation d'une réservation par le client ----------

  it("propose « Annuler » à côté de « Modifier », envoie un PATCH et affiche le succès", async () => {
    const user = userEvent.setup();
    simulerApi();
    apiClient.patch.mockResolvedValue({ data: { ...aVenirNonPayee, statut: "ANNULEE", libelleStatut: "Annulée" } });
    afficher();

    await user.click(await screen.findByRole("button", { name: /Annuler la réservation Salle Horizon/ }));

    expect(apiClient.patch).toHaveBeenCalledWith("/reservations/1/annulation");
    expect(await screen.findByText("Votre réservation a bien été annulée.")).toHaveClass("success");
    // La liste est rechargée après l'annulation (1er chargement + rechargement)
    const appelsListe = apiClient.get.mock.calls.filter(([url]) => url === "/reservations/me");
    expect(appelsListe).toHaveLength(2);
  });

  it("affiche l'erreur du serveur si l'annulation est refusée", async () => {
    const user = userEvent.setup();
    simulerApi();
    apiClient.patch.mockRejectedValue({
      response: { data: { error: "Cette réservation a déjà commencé ou est passée : elle ne peut plus être modifiée ni annulée." } },
    });
    afficher();

    await user.click(await screen.findByRole("button", { name: /Annuler la réservation Salle Horizon/ }));

    expect(await screen.findByRole("alert")).toHaveTextContent("ne peut plus être modifiée ni annulée");
  });

  it("une réservation annulée n'a plus de bouton Modifier/Annuler et affiche le statut « Annulée »", async () => {
    apiClient.get.mockImplementation((url) =>
      url === "/salles/actives"
        ? Promise.resolve({ data: sallesActives })
        : Promise.resolve({ data: { aVenir: [{ ...aVenirNonPayee, statut: "ANNULEE", libelleStatut: "Annulée" }], passees: [] } })
    );
    afficher();

    const ligne = (await screen.findByText("Salle Horizon")).closest("tr");
    expect(within(ligne).getAllByText("Annulée").length).toBeGreaterThanOrEqual(1);
    expect(within(ligne).queryByRole("button", { name: /Modifier/ })).not.toBeInTheDocument();
    expect(within(ligne).queryByRole("button", { name: /Annuler/ })).not.toBeInTheDocument();
  });

  it("estModifiable : une réservation annulée n'est ni modifiable ni ré-annulable", () => {
    expect(estModifiable({ ...aVenirNonPayee, date: "2030-01-16", statut: "ANNULEE" })).toBe(false);
  });

  it("affiche le type de salle de chaque réservation dans le tableau", async () => {
    simulerApi();
    afficher();

    expect(await screen.findByRole("columnheader", { name: "Type de salle" })).toBeInTheDocument();
    const ligneHorizon = screen.getByRole("row", { name: /Salle Horizon/ });
    const ligneZen = screen.getByRole("row", { name: /Salle Zen/ });
    expect(within(ligneHorizon).getByText("Salle de réunion")).toBeInTheDocument();
    expect(within(ligneZen).getByText("Box individuel")).toBeInTheDocument();
  });
});
