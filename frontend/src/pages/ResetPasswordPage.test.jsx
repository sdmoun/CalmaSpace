import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import ResetPasswordPage from "./ResetPasswordPage";
import apiClient from "../api/client";

vi.mock("../api/client", () => ({ default: { post: vi.fn() } }));

describe("ResetPasswordPage", () => {
  beforeEach(() => vi.clearAllMocks());

  it("refuse deux mots de passe différents sans appeler le serveur", async () => {
    render(<MemoryRouter initialEntries={["/reinitialiser-mot-de-passe?token=abc"]}><ResetPasswordPage /></MemoryRouter>);
    fireEvent.change(screen.getByLabelText("Nouveau mot de passe"), { target: { value: "premier123" } });
    fireEvent.change(screen.getByLabelText("Confirmer le mot de passe"), { target: { value: "autre12345" } });
    fireEvent.click(screen.getByRole("button", { name: "Changer le mot de passe" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("ne correspondent pas");
    expect(apiClient.post).not.toHaveBeenCalled();
  });

  it("envoie le jeton et le nouveau mot de passe", async () => {
    apiClient.post.mockResolvedValue({ data: { message: "Votre mot de passe a été réinitialisé." } });
    render(<MemoryRouter initialEntries={["/reinitialiser-mot-de-passe?token=abc"]}><ResetPasswordPage /></MemoryRouter>);
    fireEvent.change(screen.getByLabelText("Nouveau mot de passe"), { target: { value: "nouveau123" } });
    fireEvent.change(screen.getByLabelText("Confirmer le mot de passe"), { target: { value: "nouveau123" } });
    fireEvent.click(screen.getByRole("button", { name: "Changer le mot de passe" }));

    expect(await screen.findByRole("status")).toHaveTextContent("réinitialisé");
    expect(apiClient.post).toHaveBeenCalledWith("/auth/reset-password", { token: "abc", newPassword: "nouveau123" });
  });
});
