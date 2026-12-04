import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import SuiviPage from "./SuiviPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), post: vi.fn(), put: vi.fn() } };
});

function afficherPage() {
  render(
    <MemoryRouter>
      <AuthProvider>
        <SuiviPage />
      </AuthProvider>
    </MemoryRouter>
  );
}

describe("SuiviPage — planning du jour (US5.4 CA4)", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-suivi-test",
      role: "AGENT_SUIVI",
      nom: "Suivi",
      prenom: "Lea",
      email: "suivi@calmaspace.com",
    }));
    vi.clearAllMocks();
  });

  it("affiche chaque réservation du jour avec son nombre de participants et la capacité", async () => {
    apiClient.get.mockResolvedValue({
      data: [
        {
          id: 1,
          salleId: 4,
          salleNom: "Salle Horizon",
          salleCapacite: 8,
          date: "2026-12-03",
          heureDebut: "09:00:00",
          heureFin: "11:00:00",
          nature: "FORMATION_GROUPE",
          libelleNature: "Formation de groupe",
          nombrePersonnes: 6,
          client: "Sami Ben Ali",
        },
      ],
    });

    afficherPage();

    const ligne = (await screen.findByText("Salle Horizon")).closest("tr");
    expect(within(ligne).getByText("09:00 - 11:00")).toBeInTheDocument();
    expect(within(ligne).getByText("Formation de groupe")).toBeInTheDocument();
    expect(within(ligne).getByText("Sami Ben Ali")).toBeInTheDocument();
    expect(within(ligne).getByText("6 / 8")).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Participants" })).toBeInTheDocument();
  });

  it("recharge le planning quand l'agent choisit une autre date", async () => {
    const user = userEvent.setup();
    apiClient.get.mockResolvedValue({ data: [] });

    afficherPage();

    expect(await screen.findByText("Aucune réservation pour cette date.")).toBeInTheDocument();

    const champDate = screen.getByLabelText("Date du planning");
    await user.clear(champDate);
    await user.type(champDate, "2026-12-15");

    expect(apiClient.get).toHaveBeenLastCalledWith(
      "/suivi/reservations",
      { params: { date: "2026-12-15" } }
    );
  });

  it("affiche un message si le planning ne peut pas être chargé", async () => {
    apiClient.get.mockRejectedValue({ response: { data: { error: "Accès refusé" } } });

    afficherPage();

    expect(await screen.findByText("Accès refusé")).toBeInTheDocument();
  });

  it("garde le message de succès en vert après une saisie, même quand le planning se recharge", async () => {
    const user = userEvent.setup();
    apiClient.get.mockResolvedValue({ data: [] });
    apiClient.post.mockResolvedValue({
      data: {
        id: 9, salleId: 4, salleNom: "Salle Horizon", date: "2026-12-20",
        heureDebut: "09:00:00", heureFin: "11:00:00", nombrePersonnes: 2,
        nature: "REUNION", libelleNature: "Réunion", payee: false, prix: 50,
      },
    });
    afficherPage();

    await user.type(screen.getByLabelText("Email du client"), "client@calmaspace.com");
    await user.type(screen.getByLabelText("Identifiant de la salle"), "4");
    await user.type(screen.getByLabelText("Date"), "2026-12-20");
    await user.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    const message = await screen.findByText(
      "La réservation a bien été enregistrée pour client@calmaspace.com."
    );
    expect(message).toHaveClass("success");
    // Le planning a bien été rechargé (chargement initial + rechargement après la saisie)...
    expect(apiClient.get).toHaveBeenCalledTimes(2);
    // ...et le bandeau vert est toujours affiché
    expect(message).toBeInTheDocument();
  });
});

// ---------- US5.10 (GDS-449) : l'agent modifie une réservation depuis le planning ----------

describe("SuiviPage — modification d'une réservation par l'agent (US5.10)", () => {
  const reservationDuPlanning = {
    id: 7, salleId: 4, salleNom: "Salle Horizon", salleCapacite: 8, typeSalle: "Salle de réunion",
    date: "2030-01-15", heureDebut: "09:00:00", heureFin: "10:00:00",
    nature: "REUNION", libelleNature: "Réunion", nombrePersonnes: 3,
    client: "Sami Ben Ali", clientEmail: "sami@test.com",
  };
  const sallesActives = [
    { id: 4, nom: "Salle Horizon", type: "Salle de réunion", capacite: 8, equipements: [] },
    { id: 5, nom: "Salle Atelier", type: "Salle de formation", capacite: 20, equipements: [] },
  ];

  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-suivi-test", role: "AGENT_SUIVI", nom: "Suivi", prenom: "Lea", email: "suivi@calmaspace.com",
    }));
    vi.clearAllMocks();
    apiClient.get.mockImplementation((url) =>
      url === "/salles/actives"
        ? Promise.resolve({ data: sallesActives })
        : Promise.resolve({ data: [reservationDuPlanning] })
    );
  });

  // Le formulaire de modification (la page contient aussi le formulaire de saisie)
  async function ouvrirLaModification(user) {
    afficherPage();
    await user.click(await screen.findByRole("button", { name: "Modifier la réservation Salle Horizon de 09:00" }));
    const titre = await screen.findByRole("heading", { name: "Modifier la réservation" });
    return within(titre.closest("form"));
  }

  it("ouvre un formulaire pré-rempli avec la réservation et l'email du client", async () => {
    const user = userEvent.setup();
    const formulaire = await ouvrirLaModification(user);

    expect(formulaire.getByLabelText("Email du client")).toHaveValue("sami@test.com");
    expect(formulaire.getByLabelText("Salle")).toHaveValue("4");
    expect(formulaire.getByLabelText("Date")).toHaveValue("2030-01-15");
    expect(formulaire.getByLabelText("Heure de début")).toHaveValue("09:00");
    expect(formulaire.getByLabelText("Heure de fin")).toHaveValue("10:00");
    expect(formulaire.getByLabelText("Nombre de participants")).toHaveValue(3);
    expect(formulaire.getByLabelText("Nature de la réservation")).toHaveValue("REUNION");
  });

  it("envoie un PUT sur /suivi/reservations/{id}, affiche le succès et recharge le planning", async () => {
    const user = userEvent.setup();
    apiClient.put.mockResolvedValue({ data: { ...reservationDuPlanning, salleId: 5, nature: "FORMATION_GROUPE" } });
    const formulaire = await ouvrirLaModification(user);

    // Changement de salle : une réunion n'est pas possible en salle de formation -> nature réadaptée
    await user.selectOptions(formulaire.getByLabelText("Salle"), "5");
    expect(formulaire.getByLabelText("Nature de la réservation")).toHaveValue("FORMATION_GROUPE");
    await user.click(formulaire.getByRole("button", { name: "Enregistrer les modifications" }));

    expect(apiClient.put).toHaveBeenCalledWith("/suivi/reservations/7", {
      clientEmail: "sami@test.com", salleId: 5, date: "2030-01-15",
      heureDebut: "09:00", heureFin: "10:00", nombrePersonnes: 3, nature: "FORMATION_GROUPE",
    });
    expect(await formulaire.findByText("La réservation de sami@test.com a bien été modifiée.")).toHaveClass("success");
    const appelsPlanning = apiClient.get.mock.calls.filter(([url]) => url === "/suivi/reservations");
    expect(appelsPlanning).toHaveLength(2);
  });

  it("affiche le refus du serveur et garde le formulaire ouvert (CA3)", async () => {
    const user = userEvent.setup();
    apiClient.put.mockRejectedValue({
      response: { status: 409, data: { error: "La salle Salle Horizon est déjà réservée de 09:00 à 11:00." } },
    });
    const formulaire = await ouvrirLaModification(user);

    await user.click(formulaire.getByRole("button", { name: "Enregistrer les modifications" }));

    expect(await formulaire.findByRole("alert")).toHaveTextContent("déjà réservée");
    expect(formulaire.queryByText(/a bien été modifiée/)).not.toBeInTheDocument();
  });

  it("le bouton Annuler ferme le formulaire de modification", async () => {
    const user = userEvent.setup();
    const formulaire = await ouvrirLaModification(user);

    await user.click(formulaire.getByRole("button", { name: "Annuler" }));

    expect(screen.queryByRole("heading", { name: "Modifier la réservation" })).not.toBeInTheDocument();
  });
});
