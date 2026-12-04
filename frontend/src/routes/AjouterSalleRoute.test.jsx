import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import App from "../App";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), post: vi.fn() } };
});

/** Simule une session enregistrée pour le rôle donné (null = non connecté). */
function connecterEnTantQue(role) {
  localStorage.clear();
  if (role) {
    localStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({ token: "jwt", role, nom: "Test", prenom: "User", email: "u@c.com" })
    );
  }
}

function ouvrir(chemin) {
  return render(
    <MemoryRouter initialEntries={[chemin]}>
      <App />
    </MemoryRouter>
  );
}

describe("Route /salles/nouvelle — réservée au gérant (US3.1 / GDS-72)", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    apiClient.get.mockResolvedValue({ data: { types: [], equipements: [] } });
  });

  it("le gérant accède au formulaire", async () => {
    connecterEnTantQue("GERANT");
    ouvrir("/salles/nouvelle");

    expect(await screen.findByRole("heading", { name: "Ajouter une salle" })).toBeInTheDocument();
  });

  it.each(["CLIENT", "AGENT_SUIVI", "AGENT_PAIEMENT"])(
    "le rôle %s est redirigé vers la page d'accès refusé",
    async (role) => {
      connecterEnTantQue(role);
      ouvrir("/salles/nouvelle");

      expect(await screen.findByRole("heading", { name: "Acces refuse" })).toBeInTheDocument();
      expect(screen.queryByRole("heading", { name: "Ajouter une salle" })).not.toBeInTheDocument();
      // Le formulaire n'a même pas chargé le référentiel
      expect(apiClient.get).not.toHaveBeenCalledWith("/salles/referentiel");
    }
  );

  it("un visiteur non connecté est redirigé vers la connexion", async () => {
    connecterEnTantQue(null);
    ouvrir("/salles/nouvelle");

    expect(await screen.findByRole("button", { name: "Se connecter" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "Ajouter une salle" })).not.toBeInTheDocument();
  });
});
