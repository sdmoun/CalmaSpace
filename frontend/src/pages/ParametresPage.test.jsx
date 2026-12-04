import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import ParametresPage from "./ParametresPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), put: vi.fn() } };
});

const parametres = {
  heureOuverture: "08:00:00",
  heureFermeture: "22:00:00",
  dureeMaxMinutes: 120,
  battementMinutes: 15,
};

describe("ParametresPage", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-de-test",
      role: "GERANT",
      nom: "Sioud",
      prenom: "Amna",
      email: "gerant@calmaspace.com",
    }));
    vi.clearAllMocks();
    apiClient.get.mockResolvedValue({ data: parametres });
  });

  it("affiche le formulaire prérempli avec les valeurs actuelles", async () => {
    render(
      <MemoryRouter>
        <AuthProvider><ParametresPage /></AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByLabelText("Heure d'ouverture")).toHaveValue("08:00");
    expect(screen.getByLabelText("Heure de fermeture")).toHaveValue("22:00");
    expect(screen.getByLabelText(/Durée maximale/)).toHaveValue(120);
    expect(screen.getByLabelText(/Temps de battement/)).toHaveValue(15);
  });

  it("enregistre les nouvelles valeurs et affiche un message de succès", async () => {
    const user = userEvent.setup();
    apiClient.put.mockResolvedValue({
      data: { heureOuverture: "09:00:00", heureFermeture: "18:00:00", dureeMaxMinutes: 60, battementMinutes: 30 },
    });

    render(
      <MemoryRouter>
        <AuthProvider><ParametresPage /></AuthProvider>
      </MemoryRouter>
    );

    await screen.findByLabelText("Heure d'ouverture");
    await user.click(screen.getByRole("button", { name: "Enregistrer" }));

    await waitFor(() => {
      expect(apiClient.put).toHaveBeenCalledWith("/parametres", {
        heureOuverture: "08:00:00",
        heureFermeture: "22:00:00",
        dureeMaxMinutes: 120,
        battementMinutes: 15,
      });
    });
    expect(await screen.findByRole("status")).toHaveTextContent("Paramètres enregistrés avec succès.");
  });

  it("affiche l'erreur 400 sous le champ concerné", async () => {
    const user = userEvent.setup();
    apiClient.put.mockRejectedValue({
      response: {
        status: 400,
        data: {
          error: "Validation echouee",
          fields: { heureFermeture: "L'heure de fermeture doit être postérieure à l'heure d'ouverture." },
        },
      },
    });

    render(
      <MemoryRouter>
        <AuthProvider><ParametresPage /></AuthProvider>
      </MemoryRouter>
    );

    await screen.findByLabelText("Heure d'ouverture");
    await user.click(screen.getByRole("button", { name: "Enregistrer" }));

    expect(await screen.findByText(
      "L'heure de fermeture doit être postérieure à l'heure d'ouverture."
    )).toBeInTheDocument();
  });
});
