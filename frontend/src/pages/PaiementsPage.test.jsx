import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { cleanup, fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import apiClient from "../api/client";
import PaiementsPage from "./PaiementsPage";

vi.mock("../api/client", () => ({ default: { get: vi.fn(), post: vi.fn() } }));
vi.mock("../components/Navbar", () => ({ default: () => <nav aria-label="Navigation" /> }));

const reservationDuJour = {
  reservationId: 27,
  clientNom: "Lina Chokri",
  clientEmail: "lina@example.com",
  salleNom: "Salle Atlas",
  date: (() => {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")}`;
  })(),
  heureDebut: "09:00:00",
  heureFin: "10:30:00",
  montant: 30,
};

function renderPage() {
  return render(<MemoryRouter><PaiementsPage /></MemoryRouter>);
}

describe("PaiementsPage — réservations impayées du jour (US6.5)", () => {
  let toutesLesImpayees;

  beforeEach(() => {
    toutesLesImpayees = [reservationDuJour];
    vi.clearAllMocks();
    apiClient.get.mockImplementation((url) => {
      if (url === "/paiements/a-effectuer") {
        return Promise.resolve({ data: toutesLesImpayees });
      }
      if (url === "/paiements/recus") return Promise.resolve({ data: [] });
      return Promise.reject(new Error(`URL inattendue : ${url}`));
    });
  });

  afterEach(() => cleanup());

  it("affiche client, salle, créneau et montant des impayés du jour", async () => {
    toutesLesImpayees = [
      reservationDuJour,
      { ...reservationDuJour, reservationId: 28, clientNom: "Client demain", date: "2099-12-31" },
    ];
    renderPage();

    const table = await screen.findByRole("table");
    expect(within(table).getByText("Lina Chokri")).toBeInTheDocument();
    expect(within(table).getByText("Salle Atlas")).toBeInTheDocument();
    expect(within(table).getByText("09:00–10:30")).toBeInTheDocument();
    expect(within(table).getByText("30.000 TND")).toBeInTheDocument();
    expect(within(table).queryByText("Client demain")).not.toBeInTheDocument();
  });

  it("permet de choisir une date pour afficher ses réservations impayées", async () => {
    const dateChoisie = "2099-12-31";
    toutesLesImpayees = [
      reservationDuJour,
      { ...reservationDuJour, reservationId: 28, clientNom: "Client autre jour", date: dateChoisie },
    ];
    renderPage();

    fireEvent.change(await screen.findByLabelText("Date des réservations"), {
      target: { value: dateChoisie },
    });

    const table = screen.getByRole("table");
    expect(within(table).getByText("Client autre jour")).toBeInTheDocument();
    expect(within(table).queryByText("Lina Chokri")).not.toBeInTheDocument();
  });

  it("retire la réservation de la liste du jour après enregistrement du paiement", async () => {
    apiClient.post.mockImplementation(async () => {
      toutesLesImpayees = [];
      return { data: {
        id: 4, numero: "REC-TEST-AB123456", dateEmission: "2026-12-05T10:00:00",
        clientNom: "Lina Chokri", clientEmail: "lina@example.com", salleNom: "Salle Atlas",
        dateReservation: "2026-12-05", heureDebut: "09:00:00", heureFin: "10:30:00",
        montant: 30, modePaiement: "Espèces",
      } };
    });
    renderPage();

    fireEvent.change(await screen.findByLabelText("Réservation"), { target: { value: "27" } });
    fireEvent.click(screen.getByRole("button", { name: "Enregistrer et émettre le reçu" }));

    expect(await screen.findByText("Toutes les réservations du jour sont payées.")).toBeInTheDocument();
    await waitFor(() => expect(apiClient.get).toHaveBeenCalledWith("/paiements/a-effectuer"));
    expect(apiClient.post).toHaveBeenCalledWith("/paiements", {
      reservationId: 27, montant: "30.000", modePaiement: "ESPECES",
    });
  });

  it("indique quand toutes les réservations du jour sont payées", async () => {
    toutesLesImpayees = [];
    renderPage();

    expect(await screen.findByText("Toutes les réservations du jour sont payées.")).toBeInTheDocument();
  });

  it("n'affiche pas le message de liste vide si le chargement échoue", async () => {
    apiClient.get.mockRejectedValue({ response: { status: 404, data: { message: "Not Found" } } });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent("Not Found");
    expect(screen.queryByText("Toutes les réservations du jour sont payées.")).not.toBeInTheDocument();
  });
});
