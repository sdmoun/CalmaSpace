import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import TarifsPage from "./TarifsPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), put: vi.fn() } };
});

const tarifBox = {
  typeSalle: "BOX_INDIVIDUEL",
  libelleTypeSalle: "Box individuel",
  tarifHoraire: 10,
  tarifJournalier: 50,
  devise: "TND",
};

describe("TarifsPage", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-de-test",
      role: "GERANT",
      nom: "Sioud",
      prenom: "Amna",
      email: "gerant@calmaspace.com",
    }));
    vi.clearAllMocks();
    apiClient.get.mockResolvedValue({ data: [tarifBox] });
  });

  it("affiche les tarifs en DT et permet au gérant de les modifier", async () => {
    const user = userEvent.setup();
    apiClient.put.mockResolvedValue({
      data: { ...tarifBox, tarifHoraire: 12.5, tarifJournalier: 60 },
    });

    render(
      <MemoryRouter>
        <AuthProvider><TarifsPage /></AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText("Box individuel")).toBeInTheDocument();
    expect(screen.getByText(/dinars tunisiens \(DT\)/)).toBeInTheDocument();

    const hourlyInput = screen.getByRole("spinbutton", { name: "Tarif horaire - Box individuel" });
    await user.clear(hourlyInput);
    await user.type(hourlyInput, "12.5");
    await user.click(screen.getByRole("button", { name: "Enregistrer" }));

    await waitFor(() => {
      expect(apiClient.put).toHaveBeenCalledWith("/tarifs/BOX_INDIVIDUEL", {
        tarifHoraire: 12.5,
        tarifJournalier: 50,
      });
    });
    expect(await screen.findByRole("status")).toHaveTextContent("Tarifs enregistrés pour Box individuel.");
  });

  it("affiche l'erreur sous le champ concerné quand le serveur refuse un tarif (US6.1 CA2)", async () => {
    const user = userEvent.setup();
    apiClient.put.mockRejectedValue({
      response: {
        data: {
          error: "Validation echouee",
          fields: { tarifHoraire: "Le tarif horaire doit être strictement positif" },
        },
      },
    });

    render(
      <MemoryRouter>
        <AuthProvider><TarifsPage /></AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText("Box individuel")).toBeInTheDocument();

    const hourlyInput = screen.getByRole("spinbutton", { name: "Tarif horaire - Box individuel" });
    await user.clear(hourlyInput);
    await user.type(hourlyInput, "0");
    await user.click(screen.getByRole("button", { name: "Enregistrer" }));

    const erreurChamp = await screen.findByText("Le tarif horaire doit être strictement positif");
    expect(erreurChamp.closest("td")).toContainElement(hourlyInput);
  });

  it("affiche les tarifs en lecture seule pour l'agent de paiement, sans bouton d'edition", async () => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-de-test",
      role: "AGENT_PAIEMENT",
      nom: "Ben Ali",
      prenom: "Sami",
      email: "paiement@calmaspace.com",
    }));

    render(
      <MemoryRouter>
        <AuthProvider><TarifsPage /></AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByText("Box individuel")).toBeInTheDocument();
    expect(screen.queryByRole("spinbutton", { name: "Tarif horaire - Box individuel" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Enregistrer" })).not.toBeInTheDocument();
  });
});
