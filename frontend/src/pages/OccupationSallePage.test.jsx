import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import OccupationSallePage from "./OccupationSallePage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn() } };
});

describe("US4.4 - OccupationSallePage", () => {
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

  it("affiche les créneaux libre, occupé et hors ouverture et met à jour au changement de salle ou date", async () => {
    apiClient.get.mockImplementation((url) => {
      if (url === "/salles/actives") {
        return Promise.resolve({
          data: [
            { id: 4, nom: "Box 1" },
            { id: 6, nom: "Salle Zen" },
          ],
        });
      }
      if (url === "/salles/4/occupation") {
        return Promise.resolve({
          data: {
            salleId: 4,
            salleNom: "Box 1",
            date: "2026-12-10",
            heureOuverture: "08:00:00",
            heureFermeture: "22:00:00",
            creneaux: [
              { heureDebut: "00:00:00", heureFin: "08:00:00", statut: "INDISPONIBLE_HORS_OUVERTURE" },
              { heureDebut: "08:00:00", heureFin: "10:00:00", statut: "LIBRE" },
              { heureDebut: "10:00:00", heureFin: "12:00:00", statut: "OCCUPE" },
              { heureDebut: "12:00:00", heureFin: "22:00:00", statut: "LIBRE" },
              { heureDebut: "22:00:00", heureFin: "23:59:00", statut: "INDISPONIBLE_HORS_OUVERTURE" },
            ],
          },
        });
      }
      return Promise.resolve({
        data: {
          salleId: 6,
          salleNom: "Salle Zen",
          date: "2026-12-15",
          heureOuverture: "08:00:00",
          heureFermeture: "22:00:00",
          creneaux: [
            { heureDebut: "08:00:00", heureFin: "22:00:00", statut: "LIBRE" },
          ],
        },
      });
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <OccupationSallePage />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText("08:00 - 10:00")).toBeInTheDocument();
    expect(screen.getByText("10:00 - 12:00")).toBeInTheDocument();
    expect(screen.getAllByText("Libre").length).toBeGreaterThanOrEqual(2);
    expect(screen.getAllByText("Occupé").length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText("Hors ouverture").length).toBeGreaterThanOrEqual(2);

    fireEvent.change(screen.getByLabelText("Salle"), { target: { value: "6" } });
    fireEvent.change(screen.getByLabelText("Journée"), { target: { value: "2026-12-15" } });

    await waitFor(() => {
      expect(apiClient.get).toHaveBeenCalledWith("/salles/6/occupation", {
        params: { date: "2026-12-15" },
      });
    });
    expect(await screen.findByRole("rowheader", { name: "08:00 - 22:00" })).toBeInTheDocument();
  });

  it("affiche un message d'erreur si le chargement échoue", async () => {
    apiClient.get.mockImplementation((url) => {
      if (url === "/salles/actives") {
        return Promise.resolve({ data: [{ id: 4, nom: "Box 1" }] });
      }
      return Promise.reject({ response: { data: { error: "Erreur occupation." } } });
    });

    render(
      <MemoryRouter>
        <AuthProvider>
          <OccupationSallePage />
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByRole("alert")).toHaveTextContent("Erreur occupation.");
  });
});
