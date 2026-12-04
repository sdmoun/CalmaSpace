import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import AjouterSallePage from "./AjouterSallePage";
import SallesPage from "./SallesPage";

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

  // ---------- GDS-71 / CA2 : validation côté formulaire ----------

  it("refuse un formulaire vide avec un message par champ obligatoire, sans appeler l'API", async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByLabelText("Nom");

    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(screen.getByText("Le nom de la salle est obligatoire")).toBeInTheDocument();
    expect(screen.getByText("Le type de salle est obligatoire")).toBeInTheDocument();
    expect(screen.getByText("La capacité est obligatoire")).toBeInTheDocument();
    expect(apiClient.post).not.toHaveBeenCalled();
  });

  it("refuse un nom composé uniquement d'espaces", async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user, { nom: "    " });
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(screen.getByText("Le nom de la salle est obligatoire")).toBeInTheDocument();
    expect(apiClient.post).not.toHaveBeenCalled();
  });

  it.each([
    ["0", "La capacité doit être un entier strictement positif"],
    ["-1", "La capacité doit être un entier strictement positif"],
    ["2.5", "La capacité doit être un nombre entier"],
  ])("refuse la capacité %s et conserve les valeurs saisies", async (capacite, message) => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user, { capacite });
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(screen.getByText(message)).toBeInTheDocument();
    expect(apiClient.post).not.toHaveBeenCalled();
    expect(screen.getByLabelText("Nom")).toHaveValue("Salle Nova");
    expect(screen.getByLabelText("Type")).toHaveValue("SALLE_DE_REUNION");
    expect(screen.getByLabelText("Capacité")).toHaveValue(Number(capacite));
    expect(screen.getByRole("checkbox", { name: "Tableau blanc" })).toBeChecked();
  });

  it("accepte une capacité égale à 1", async () => {
    const user = userEvent.setup();
    apiClient.post.mockResolvedValue({ status: 201, data: { id: 3, nom: "Box Solo" } });
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user, { nom: "Box Solo", type: "BOX_INDIVIDUEL", capacite: "1" });
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    await waitFor(() => expect(apiClient.post).toHaveBeenCalled());
    expect(apiClient.post.mock.calls[0][1].capacite).toBe(1);
  });

  // ---------- GDS-74 : messages de succès et d'erreur ----------

  it("après un ajout réussi, affiche un message de succès sur la liste des salles", async () => {
    const user = userEvent.setup();
    apiClient.post.mockResolvedValue({ status: 201, data: { id: 9, nom: "Salle Nova" } });
    render(
      <MemoryRouter initialEntries={["/salles/nouvelle"]}>
        <AuthProvider>
          <Routes>
            <Route path="/salles/nouvelle" element={<AjouterSallePage />} />
            <Route path="/salles" element={<SallesPage />} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    );
    await screen.findByLabelText("Nom");
    // La liste renvoyée après l'ajout contient la nouvelle salle
    apiClient.get.mockResolvedValue({
      data: [{ id: 9, nom: "Salle Nova", type: "Salle de réunion", capacite: 8, equipements: [], active: true }],
    });

    await remplirFormulaire(user);
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Salle « Salle Nova » ajoutée avec succès");
    expect(await screen.findByRole("cell", { name: "Salle Nova" })).toBeInTheDocument();
  });

  it("nom déjà utilisé (409) : message clair sous le champ Nom et valeurs conservées", async () => {
    const user = userEvent.setup();
    apiClient.post.mockRejectedValue({
      response: { status: 409, data: { error: "Une salle porte déjà ce nom : Salle Nova" } },
    });
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user);
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    const message = await screen.findByText("Une salle porte déjà ce nom : Salle Nova");
    expect(screen.getByLabelText("Nom")).toHaveAccessibleDescription(message.textContent);
    expect(screen.getByLabelText("Nom")).toHaveValue("Salle Nova");
    expect(screen.queryByText("Page liste des salles")).not.toBeInTheDocument();
  });

  it("accès refusé (403) : message d'accès refusé", async () => {
    const user = userEvent.setup();
    apiClient.post.mockRejectedValue({
      response: { status: 403, data: { error: "Acces refuse", message: "Vous n'avez pas les droits..." } },
    });
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user);
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Accès refusé : seul le gérant peut ajouter une salle."
    );
  });

  it("serveur injoignable : message d'erreur réseau", async () => {
    const user = userEvent.setup();
    apiClient.post.mockRejectedValue(new Error("Network Error"));
    renderPage();
    await screen.findByLabelText("Nom");

    await remplirFormulaire(user);
    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Impossible de contacter le serveur. Vérifiez votre connexion puis réessayez."
    );
  });

  it("erreur de validation : le message est relié au champ concerné", async () => {
    const user = userEvent.setup();
    renderPage();
    await screen.findByLabelText("Nom");

    await user.click(screen.getByRole("button", { name: "Ajouter" }));

    expect(screen.getByLabelText("Capacité")).toHaveAccessibleDescription("La capacité est obligatoire");
    expect(screen.getByLabelText("Capacité")).toHaveAttribute("aria-invalid", "true");
  });

  it("affiche une erreur si le référentiel ne peut pas être chargé", async () => {
    apiClient.get.mockRejectedValue({ response: { status: 500 } });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Impossible de charger les types et équipements de salle."
    );
  });
});
