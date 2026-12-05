import { beforeEach, describe, expect, it, vi } from "vitest";
import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import ForgotPasswordPage from "./ForgotPasswordPage";
import apiClient from "../api/client";

vi.mock("../api/client", () => ({ default: { post: vi.fn() } }));

describe("ForgotPasswordPage", () => {
  beforeEach(() => vi.clearAllMocks());

  it("envoie l'email et affiche un message générique", async () => {
    apiClient.post.mockResolvedValue({ data: { message: "Si un compte correspond à cette adresse, un lien de réinitialisation lui a été envoyé." } });
    render(<MemoryRouter><ForgotPasswordPage /></MemoryRouter>);
    fireEvent.change(screen.getByLabelText("Email"), { target: { value: " eya@example.com " } });
    fireEvent.click(screen.getByRole("button", { name: "Envoyer le lien" }));

    expect(await screen.findByRole("status")).toHaveTextContent("Si un compte correspond");
    expect(apiClient.post).toHaveBeenCalledWith("/auth/forgot-password", { email: "eya@example.com" });
  });
});
