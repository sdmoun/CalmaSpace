import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import MesReservationsPage from "./MesReservationsPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn() } };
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
});
