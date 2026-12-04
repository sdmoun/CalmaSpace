import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import SuiviPage from "./SuiviPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), post: vi.fn() } };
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
