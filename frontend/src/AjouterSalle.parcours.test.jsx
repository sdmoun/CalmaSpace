import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient from "./api/client";
import App from "./App";

/*
 * US3.1 / GDS-75 : parcours complet du gérant dans l'application React.
 * Tout est réel (routes, page de connexion, AuthContext, protection des routes, pages)
 * SAUF le serveur : apiClient est remplacé par un petit "faux backend" en mémoire.
 * Le comportement du vrai backend est vérifié par AjouterSalleE2ETest.java.
 */
vi.mock("./api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn(), post: vi.fn() } };
});

const REFERENTIEL = {
  types: [
    { code: "BOX_INDIVIDUEL", libelle: "Box individuel" },
    { code: "SALLE_DE_FORMATION", libelle: "Salle de formation" },
  ],
  equipements: ["Micro", "Vidéoprojecteur"],
};

/** Faux backend : garde la liste des salles en mémoire et applique la règle d'unicité. */
function installerFauxBackend() {
  const salles = [
    { id: 1, nom: "Box Alpha", type: "Box individuel", capacite: 1, equipements: [], active: true },
  ];

  apiClient.get.mockImplementation(async (url) => {
    if (url === "/salles") return { data: [...salles] };
    if (url === "/salles/referentiel") return { data: REFERENTIEL };
    throw new Error(`GET inattendu : ${url}`);
  });

  apiClient.post.mockImplementation(async (url, body) => {
    if (url === "/auth/login") {
      return {
        data: { token: "jwt-gerant", role: "GERANT", nom: "Sioud", prenom: "Amna", email: body.email },
      };
    }
    if (url === "/salles") {
      const existe = salles.some((s) => s.nom.trim().toLowerCase() === body.nom.trim().toLowerCase());
      if (existe) {
        const err = new Error("409");
        err.response = { status: 409, data: { error: `Une salle porte déjà ce nom : ${body.nom}` } };
        throw err;
      }
      const libelle = REFERENTIEL.types.find((t) => t.code === body.type).libelle;
      const creee = { id: salles.length + 1, ...body, type: libelle, active: true };
      salles.push(creee);
      return { status: 201, data: creee };
    }
    throw new Error(`POST inattendu : ${url}`);
  });
}

async function seConnecterEnGerant(user) {
  render(
    <MemoryRouter initialEntries={["/login"]}>
      <App />
    </MemoryRouter>
  );
  await user.type(screen.getByLabelText("Email"), "gerant@calmaspace.com");
  await user.type(screen.getByLabelText("Mot de passe"), "Password123!");
  await user.click(screen.getByRole("button", { name: "Se connecter" }));
  // Le gérant arrive sur la gestion des salles
  expect(await screen.findByRole("heading", { name: "Gestion des salles" })).toBeInTheDocument();
}

async function remplirEtEnvoyer(user, { nom, capacite }) {
  await user.click(screen.getByRole("button", { name: "Ajouter une salle" }));
  expect(await screen.findByRole("heading", { name: "Ajouter une salle" })).toBeInTheDocument();

  await user.type(screen.getByLabelText("Nom"), nom);
  await user.selectOptions(screen.getByLabelText("Type"), "SALLE_DE_FORMATION");
  await user.type(screen.getByLabelText("Capacité"), capacite);
  await user.click(screen.getByRole("checkbox", { name: "Vidéoprojecteur" }));
  await user.click(screen.getByRole("button", { name: "Ajouter" }));
}

describe("Parcours complet : le gérant ajoute une salle", () => {
  beforeEach(() => {
    localStorage.clear();
    vi.clearAllMocks();
    installerFauxBackend();
  });

  it("succès : connexion → formulaire → ajout → message de succès → salle visible dans la liste", async () => {
    const user = userEvent.setup();
    await seConnecterEnGerant(user);

    await remplirEtEnvoyer(user, { nom: "Salle Atlas", capacite: "15" });

    expect(await screen.findByRole("status")).toHaveTextContent("Salle « Salle Atlas » ajoutée avec succès");
    const ligne = (await screen.findByRole("cell", { name: "Salle Atlas" })).closest("tr");
    expect(within(ligne).getByText("Salle de formation")).toBeInTheDocument();
    expect(within(ligne).getByText("15")).toBeInTheDocument();
    expect(within(ligne).getByText("Vidéoprojecteur")).toBeInTheDocument();
  });

  it("échec : un nom déjà utilisé affiche l'erreur et le gérant reste sur le formulaire", async () => {
    const user = userEvent.setup();
    await seConnecterEnGerant(user);

    await remplirEtEnvoyer(user, { nom: "box alpha", capacite: "2" });

    expect(await screen.findByText("Une salle porte déjà ce nom : box alpha")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Ajouter une salle" })).toBeInTheDocument();
    expect(screen.getByLabelText("Nom")).toHaveValue("box alpha");
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });

  it("échec : une capacité invalide est refusée avant tout envoi au serveur", async () => {
    const user = userEvent.setup();
    await seConnecterEnGerant(user);

    await remplirEtEnvoyer(user, { nom: "Salle Atlas", capacite: "0" });

    expect(screen.getByText("La capacité doit être un entier strictement positif")).toBeInTheDocument();
    expect(apiClient.post).not.toHaveBeenCalledWith("/salles", expect.anything());
  });
});
