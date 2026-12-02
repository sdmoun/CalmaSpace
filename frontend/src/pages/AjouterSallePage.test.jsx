import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import AjouterSallePage from "./AjouterSallePage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), post: vi.fn() } };
});

// Référentiel renvoyé par GET /salles/referentiel (construit côté backend depuis les enums)
const referentiel = {
  types: [
    { code: "BOX_INDIVIDUEL", libelle: "Box individuel" },
    { code: "SALLE_DE_GROUPE", libelle: "Salle de groupe" },
    { code: "SALLE_DE_REUNION", libelle: "Salle de réunion" },
    { code: "SALLE_DE_FORMATION", libelle: "Salle de formation" },
  ],
  equipements: ["Écran", "Tableau blanc", "Vidéoprojecteur"],
};

function renderPage() {
  return render(
    <MemoryRouter initialEntries={["/salles/nouvelle"]}>
      <AuthProvider>
        <Routes>
          <Route path="/salles/nouvelle" element={<AjouterSallePage />} />
          <Route path="/salles" element={<p>Page liste des salles</p>} />
        </Routes>
      </AuthProvider>
    </MemoryRouter>
  );
}

/** Remplit le formulaire avec des valeurs valides. */
async function remplirFormulaire(user, { nom = "Salle Nova", type = "SALLE_DE_REUNION", capacite = "8" } = {}) {
  await user.type(screen.getByLabelText("Nom"), nom);
  await user.selectOptions(screen.getByLabelText("Type"), type);
  await user.type(screen.getByLabelText("Capacité"), capacite);
  await user.click(screen.getByRole("checkbox", { name: "Tableau blanc" }));
  await user.click(screen.getByRole("checkbox", { name: "Vidéoprojecteur" }));
}

describe("AjouterSallePage", () => {
  beforeEach(() => {
    localStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({ token: "jwt", role: "GERANT", nom: "Sioud", prenom: "Amna", email: "g@c.com" })
    );
    vi.clearAllMocks();
    apiClient.get.mockResolvedValue({ data: referentiel });
  });

  // ---------- GDS-70 / CA1 : les champs du formulaire ----------

  it("affiche les champs nom, type (liste), capacité et équipements (choix multiple)", async () => {
    renderPage();

    expect(await screen.findByRole("heading", { name: "Ajouter une salle" })).toBeInTheDocument();
    expect(apiClient.get).toHaveBeenCalledWith("/salles/referentiel");

    expect(screen.getByLabelText("Nom")).toHaveAttribute("type", "text");

    const type = screen.getByLabelText("Type");
    expect(type.tagName).toBe("SELECT");
    const options = within(type).getAllByRole("option").map((o) => o.textContent);
    expect(options).toEqual([
      "-- Choisir un type --",
      "Box individuel",
      "Salle de groupe",
      "Salle de réunion",
      "Salle de formation",
    ]);

    expect(screen.getByLabelText("Capacité")).toHaveAttribute("type", "number");

    const groupe = screen.getByRole("group", { name: "Équipements" });
    const cases = within(groupe).getAllByRole("checkbox");
    expect(cases).toHaveLength(3);
    expect(cases.every((c) => !c.checked)).toBe(true);
  });

  it("envoie nom, type, capacité et équipements cochés au backend", async () => {
    const user = userEvent.setup();
    apiClient.post.mockResolvedValue({ status: 201, data: { id: 9, nom: "Salle Nova" } });
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user);
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    await waitFor(() => {
      expect(apiClient.post).toHaveBeenCalledWith("/salles", {
        nom: "Salle Nova",
        type: "SALLE_DE_REUNION",
        capacite: 8,
        equipements: ["Tableau blanc", "Vidéoprojecteur"],
      });
    });
  });

  it("conserve les valeurs saisies quand le backend renvoie une erreur de validation", async () => {
    const user = userEvent.setup();
    apiClient.post.mockRejectedValue({
      response: {
        status: 400,
        data: { error: "Validation echouee", fields: { equipements: "Équipement inconnu : Laser" } },
      },
    });
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user);
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(await screen.findByText("Équipement inconnu : Laser")).toBeInTheDocument();
    expect(screen.getByLabelText("Nom")).toHaveValue("Salle Nova");
    expect(screen.getByLabelText("Type")).toHaveValue("SALLE_DE_REUNION");
    expect(screen.getByLabelText("Capacité")).toHaveValue(8);
    expect(screen.getByRole("checkbox", { name: "Tableau blanc" })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: "Vidéoprojecteur" })).toBeChecked();
    expect(screen.getByRole("checkbox", { name: "Écran" })).not.toBeChecked();
  });

  it("affiche une erreur si le référentiel ne peut pas être chargé", async () => {
    apiClient.get.mockRejectedValue({ response: { status: 500 } });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Impossible de charger les types et équipements de salle."
    );
  });
});
