import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AuthProvider } from "../context/AuthContext";
import { STORAGE_KEY } from "../api/client";
import DashboardPage from "./DashboardPage";

describe("DashboardPage", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-de-test",
      role: "CLIENT",
      nom: "Dupont",
      prenom: "Jean",
      email: "client@calmaspace.com",
    }));
  });

  it("envoie directement le client vers la recherche sans afficher l'accueil redondant", async () => {
    render(
      <MemoryRouter initialEntries={["/"]}>
        <AuthProvider>
          <Routes>
            <Route path="/" element={<DashboardPage />} />
            <Route path="/recherche-salles" element={<h1>Recherche des salles</h1>} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    );

    expect(await screen.findByRole("heading", { name: "Recherche des salles" })).toBeInTheDocument();
    expect(screen.queryByText("Bienvenue, Jean")).not.toBeInTheDocument();
  });
});
