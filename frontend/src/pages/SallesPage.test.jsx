import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import SallesPage from "./SallesPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn() } };
});

describe("SallesPage — accès à l'ajout (US3.1)", () => {
  beforeEach(() => {
    localStorage.setItem(
      STORAGE_KEY,
      JSON.stringify({ token: "jwt", role: "GERANT", nom: "Sioud", prenom: "Amna", email: "g@c.com" })
    );
    vi.clearAllMocks();
    apiClient.get.mockResolvedValue({ data: [] });
  });

  it("le bouton « Ajouter une salle » est actif et ouvre le formulaire", async () => {
    const user = userEvent.setup();
    render(
      <MemoryRouter initialEntries={["/salles"]}>
        <AuthProvider>
          <Routes>
            <Route path="/salles" element={<SallesPage />} />
            <Route path="/salles/nouvelle" element={<p>Formulaire ajout</p>} />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    );

    const bouton = await screen.findByRole("button", { name: "Ajouter une salle" });
    expect(bouton).toBeEnabled();

    await user.click(bouton);

    expect(await screen.findByText("Formulaire ajout")).toBeInTheDocument();
  });
});
