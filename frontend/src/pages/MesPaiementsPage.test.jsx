import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import apiClient, { STORAGE_KEY } from "../api/client";
import { AuthProvider } from "../context/AuthContext";
import MesPaiementsPage from "./MesPaiementsPage";

vi.mock("../api/client", async (importOriginal) => {
  const actual = await importOriginal();
  return { ...actual, default: { get: vi.fn() } };
});

// Réponse de GET /reservations/me/paiements : 1 réservation non payée puis 2 paiements
const historique = {
  totalPaye: 90,
  lignes: [
    {
      reservationId: 3, salleNom: "Salle Horizon", dateReservation: "2030-01-16",
      heureDebut: "14:00:00", heureFin: "15:30:00", montant: 45, payee: false,
      recuId: null, numeroRecu: null, datePaiement: null, modePaiement: null,
    },
    {
      reservationId: 2, salleNom: "Salle Horizon", dateReservation: "2030-01-15",
      heureDebut: "11:00:00", heureFin: "13:00:00", montant: 60, payee: true,
      recuId: 12, numeroRecu: "REC-20261120-AAAA0002", datePaiement: "2026-11-20T15:30:00", modePaiement: "Carte bancaire",
    },
    {
      reservationId: 1, salleNom: "Box Alpha", dateReservation: "2030-01-15",
      heureDebut: "09:00:00", heureFin: "10:00:00", montant: 30, payee: true,
      recuId: 11, numeroRecu: "REC-20261101-AAAA0001", datePaiement: "2026-11-01T10:00:00", modePaiement: "Espèces",
    },
  ],
};

const recu12 = {
  id: 12, numero: "REC-20261120-AAAA0002", dateEmission: "2026-11-20T15:30:00",
  clientNom: "Alice Martin", clientEmail: "alice@test.com", salleNom: "Salle Horizon",
  dateReservation: "2030-01-15", heureDebut: "11:00:00", heureFin: "13:00:00",
  montant: 60, modePaiement: "Carte bancaire",
};

function afficherPage() {
  render(
    <MemoryRouter>
      <AuthProvider>
        <MesPaiementsPage />
      </AuthProvider>
    </MemoryRouter>
  );
}

function simulerApi() {
  apiClient.get.mockImplementation((url) => {
    if (url === "/reservations/me/paiements") return Promise.resolve({ data: historique });
    if (url === "/reservations/me/recus/12") return Promise.resolve({ data: recu12 });
    if (url === "/reservations/me/recus/12/pdf") {
      return Promise.resolve({ data: new Blob(["%PDF-1.4"], { type: "application/pdf" }) });
    }
    return Promise.reject(new Error(`URL inattendue : ${url}`));
  });
}

describe("MesPaiementsPage (US6.6)", () => {
  beforeEach(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: "jwt-client-test", role: "CLIENT", nom: "Martin", prenom: "Alice", email: "alice@test.com",
    }));
    vi.clearAllMocks();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("liste les paiements avec toutes leurs informations et le total payé (CA1, CA2)", async () => {
    simulerApi();
    afficherPage();

    expect(await screen.findByLabelText("Total payé")).toHaveTextContent("Total payé : 90.000 TND");
    const ligne = screen.getByText("REC-20261120-AAAA0002").closest("tr");
    expect(within(ligne).getByText("Salle Horizon")).toBeInTheDocument();
    expect(within(ligne).getByText("60.000 TND")).toBeInTheDocument();
    expect(within(ligne).getByText("Carte bancaire")).toBeInTheDocument();
    expect(within(ligne).getByText(/11:00 - 13:00/)).toBeInTheDocument();
    // Ordre reçu du serveur conservé : non payée, puis paiement récent, puis ancien
    const lignes = screen.getAllByRole("row").slice(1);
    expect(lignes[1]).toHaveTextContent("REC-20261120-AAAA0002");
    expect(lignes[2]).toHaveTextContent("REC-20261101-AAAA0001");
  });

  it("réservation non payée : statut « Non payée » et aucun bouton de reçu (CA6)", async () => {
    simulerApi();
    afficherPage();

    const ligneNonPayee = (await screen.findByText("Non payée")).closest("tr");
    expect(within(ligneNonPayee).getByText("45.000 TND (à payer)")).toBeInTheDocument();
    expect(within(ligneNonPayee).queryByRole("button")).not.toBeInTheDocument();
    // Les 2 paiements ont chacun leurs 2 boutons
    expect(screen.getAllByRole("button", { name: /^Afficher le reçu/ })).toHaveLength(2);
    expect(screen.getAllByRole("button", { name: /en PDF$/ })).toHaveLength(2);
  });

  it("aucune réservation : message clair (CA6)", async () => {
    apiClient.get.mockResolvedValue({ data: { totalPaye: 0, lignes: [] } });
    afficherPage();

    expect(await screen.findByText("Vous n'avez encore aucune réservation ni aucun paiement.")).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
  });

  it("affiche un message si l'historique ne peut pas être chargé", async () => {
    apiClient.get.mockRejectedValue({ response: { status: 500, data: {} } });
    afficherPage();

    expect(await screen.findByRole("alert")).toHaveTextContent("Impossible de charger vos paiements.");
  });

  it("affiche le reçu et permet de l'imprimer (CA3)", async () => {
    const user = userEvent.setup();
    simulerApi();
    const imprimer = vi.spyOn(window, "print").mockImplementation(() => {});
    afficherPage();

    await user.click(await screen.findByRole("button", { name: "Afficher le reçu REC-20261120-AAAA0002" }));

    const recu = await screen.findByRole("region", { name: "Reçu de paiement" });
    expect(apiClient.get).toHaveBeenCalledWith("/reservations/me/recus/12");
    expect(within(recu).getByText("REC-20261120-AAAA0002")).toBeInTheDocument();
    expect(within(recu).getByText("Alice Martin")).toBeInTheDocument();
    expect(within(recu).getByText("60.000 TND")).toBeInTheDocument();

    await user.click(within(recu).getByRole("button", { name: "Imprimer" }));
    expect(imprimer).toHaveBeenCalled();
  });

  it("télécharge le reçu en PDF, nommé avec son numéro (CA4)", async () => {
    const user = userEvent.setup();
    simulerApi();
    // jsdom ne sait pas créer de lien vers un fichier : on simule URL.createObjectURL
    URL.createObjectURL = vi.fn(() => "blob:recu");
    URL.revokeObjectURL = vi.fn();
    let lienClique = null;
    vi.spyOn(HTMLAnchorElement.prototype, "click").mockImplementation(function enregistrer() {
      lienClique = this;
    });
    afficherPage();

    await user.click(await screen.findByRole("button", { name: "Télécharger le reçu REC-20261120-AAAA0002 en PDF" }));

    expect(apiClient.get).toHaveBeenCalledWith("/reservations/me/recus/12/pdf", { responseType: "blob" });
    expect(lienClique).not.toBeNull();
    expect(lienClique.download).toBe("recu-REC-20261120-AAAA0002.pdf");
    expect(lienClique.href).toBe("blob:recu");
  });

  it("affiche une erreur si le téléchargement échoue", async () => {
    const user = userEvent.setup();
    apiClient.get.mockImplementation((url) =>
      url === "/reservations/me/paiements"
        ? Promise.resolve({ data: historique })
        : Promise.reject({ response: { status: 403 } })
    );
    afficherPage();

    await user.click(await screen.findByRole("button", { name: "Télécharger le reçu REC-20261120-AAAA0002 en PDF" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Impossible de télécharger ce reçu.");
  });

  it("réservation payée sans reçu : affichée comme payée, « Reçu non disponible », sans bouton", async () => {
    apiClient.get.mockResolvedValue({ data: {
      totalPaye: 60,
      lignes: [{
        reservationId: 9, salleNom: "Salle Milo", dateReservation: "2026-12-01",
        heureDebut: "10:00:00", heureFin: "12:00:00", montant: 60, payee: true,
        recuId: null, numeroRecu: null, datePaiement: null, modePaiement: null,
      }],
    } });
    afficherPage();

    const ligne = (await screen.findByText("Salle Milo")).closest("tr");
    expect(within(ligne).getByText("Reçu non disponible")).toBeInTheDocument();
    expect(within(ligne).getByText("60.000 TND")).toBeInTheDocument();
    expect(within(ligne).queryByText("Non payée")).not.toBeInTheDocument();
    expect(within(ligne).queryByRole("button")).not.toBeInTheDocument();
  });

  it("le menu du client contient « Mes paiements »", async () => {
    simulerApi();
    afficherPage();

    expect(await screen.findByRole("link", { name: "Mes paiements" })).toHaveAttribute("href", "/mes-paiements");
  });
});
