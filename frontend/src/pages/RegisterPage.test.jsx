import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import apiClient from "../api/client";
import RegisterPage from "./RegisterPage";

vi.mock("../api/client", () => ({ default: { post: vi.fn() } }));

describe("RegisterPage", () => {
  beforeEach(() => vi.clearAllMocks());
  afterEach(() => cleanup());

  it("soumet les informations client et confirme la création", async () => {
    apiClient.post.mockResolvedValue({ data: { role: "CLIENT" } });
    render(<MemoryRouter><RegisterPage /></MemoryRouter>);

    fireEvent.change(screen.getByLabelText("Nom"), { target: { value: "Dupont" } });
    fireEvent.change(screen.getByLabelText("Prénom"), { target: { value: "Eya" } });
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: "eya@example.com" } });
    fireEvent.change(screen.getByLabelText("Type de profil"), { target: { value: "ETUDIANT" } });
    fireEvent.change(screen.getByLabelText("Mot de passe"), { target: { value: "secret123" } });
    fireEvent.click(screen.getByRole("button", { name: "Créer mon compte" }));

    await waitFor(() => expect(apiClient.post).toHaveBeenCalledWith("/auth/register", {
      nom: "Dupont", prenom: "Eya", email: "eya@example.com", telephone: null,
      password: "secret123", profilType: "ETUDIANT",
    }));
    expect(apiClient.post.mock.calls[0][1]).not.toHaveProperty("role");
    expect(await screen.findByRole("status")).toHaveTextContent("Votre compte a été créé");
  });

  it("affiche un message si l'adresse est déjà utilisée", async () => {
    apiClient.post.mockRejectedValue({ response: { status: 409 } });
    render(<MemoryRouter><RegisterPage /></MemoryRouter>);
    fireEvent.change(screen.getByLabelText("Nom"), { target: { value: "Dupont" } });
    fireEvent.change(screen.getByLabelText("Prénom"), { target: { value: "Eya" } });
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: "eya@example.com" } });
    fireEvent.change(screen.getByLabelText("Type de profil"), { target: { value: "ETUDIANT" } });
    fireEvent.change(screen.getByLabelText("Mot de passe"), { target: { value: "secret123" } });
    fireEvent.click(screen.getByRole("button", { name: "Créer mon compte" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("déjà utilisée");
  });
});
