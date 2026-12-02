import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import RechercheSallesPage from "./RechercheSallesPage";
import SalleDetailsPage from "./SalleDetailsPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn() } };
});

const salle = {
  id: 42,
  nom: "Salle Orion",
  type: "Salle de réunion",
  capacite: 12,
  equipements: ["Tableau blanc", "Visioconférence"],
  tarif: {
    typeSalle: "SALLE_DE_REUNION",
    libelleTypeSalle: "Salle de réunion",
    tarifHoraire: 30,
    tarifJournalier: 180,
    devise: "TND",
  },
};

function renderSalleApp(initialPath = "/recherche-salles") {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <AuthProvider>
        <Routes>
          <Route path="/recherche-salles" element={<RechercheSallesPage />} />
          <Route path="/salles/:id/details" element={<SalleDetailsPage />} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>
  );
}

describe("US4.3 - consultation des détails d'une salle", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-de-test",
      role: "CLIENT",
      nom: "Dupont",
      prenom: "Jean",
      email: "client@calmaspace.com",
    }));
    vi.clearAllMocks();
  });

  it("ouvre les détails depuis une salle trouvée et affiche ses caractéristiques", async () => {
    apiClient.get.mockImplementation((path) => {
      if (path === "/salles/equipements") {
        return Promise.resolve({ data: salle.equipements });
      }
      if (path === "/salles/disponibles") {
        return Promise.resolve({ data: [salle] });
      }
      if (path === "/salles/42/details") {
        return Promise.resolve({ data: salle });
      }
      return Promise.reject(new Error(`Requête inattendue : ${path}`));
    });

    renderSalleApp();

    fireEvent.click(await screen.findByRole("link", { name: "Voir les détails de Salle Orion" }));

    expect(await screen.findByRole("heading", { name: "Salle Orion" })).toBeInTheDocument();
    expect(screen.getByText("Salle de réunion")).toBeInTheDocument();
    expect(screen.getByText("12 personnes")).toBeInTheDocument();
    expect(screen.getByText("Tableau blanc")).toBeInTheDocument();
    expect(screen.getByText("Visioconférence")).toBeInTheDocument();
    expect(screen.getByText("30 DT")).toBeInTheDocument();
    expect(screen.getByText("180 DT")).toBeInTheDocument();
    expect(apiClient.get).toHaveBeenCalledWith("/salles/42/details");
  });

  it("explique qu'une salle renvoyée en 404 n'est plus disponible", async () => {
    apiClient.get.mockRejectedValue({ response: { status: 404 } });

    renderSalleApp("/salles/42/details");

    await waitFor(() => {
      expect(screen.getByRole("alert")).toHaveTextContent("Cette salle n’est plus disponible.");
    });
    expect(screen.getByRole("link", { name: "Rechercher une autre salle" })).toHaveAttribute(
      "href",
      "/recherche-salles"
    );
  });

  it("affiche un message clair quand le backend ne répond pas", async () => {
    apiClient.get.mockRejectedValue(new Error("Network Error"));

    renderSalleApp("/salles/42/details");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Le serveur ne répond pas. Vérifiez que le backend est démarré."
    );
  });

  it("ne plante pas si l'ancienne API ne fournit pas encore les tarifs", async () => {
    apiClient.get.mockResolvedValue({ data: { ...salle, tarif: null } });

    renderSalleApp("/salles/42/details");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Les détails reçus sont incomplets. Redémarrez le backend pour charger les tarifs."
    );
  });
});
