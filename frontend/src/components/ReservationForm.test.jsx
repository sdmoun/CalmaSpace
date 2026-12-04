import { fireEvent, render, screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import apiClient from "../api/client";
import ReservationForm, { formatDuree, formatMontant } from "./ReservationForm";

vi.mock("../api/client", () => ({
  default: { post: vi.fn(), get: vi.fn(), put: vi.fn() },
}));

const estimation45 = {
  salleId: 4, typeSalle: "Salle de réunion", dureeMinutes: 90,
  tarifHoraire: 30, tarifJournalier: 180, prix: 45, plafondJournalierApplique: false,
};

describe("ReservationForm", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    // US6.2 : par défaut, l'estimation du prix répond 1 h 30 × 30 DT/h = 45 DT
    apiClient.get.mockResolvedValue({ data: estimation45 });
  });

  it("bloque côté formulaire si l'heure de fin est antérieure ou égale au début", () => {
    render(<ReservationForm salleId={6} />);

    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-15" } });
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "14:00" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "14:00" } });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    expect(apiClient.post).not.toHaveBeenCalled();
    expect(screen.getByRole("alert")).toHaveTextContent(
      "L'heure de fin doit être postérieure à l'heure de début."
    );
  });

  it("affiche le message d'erreur renvoyé par l'API (ex. durée maximale dépassée) pour l'agent de suivi", async () => {
    apiClient.post.mockRejectedValue({
      response: {
        data: { error: "La durée maximale d'une réservation est de 2 h." },
      },
    });

    render(<ReservationForm isAgentMode />);

    fireEvent.change(screen.getByLabelText("Email du client"), {
      target: { value: "client@calmaspace.com" },
    });
    fireEvent.change(screen.getByLabelText("Identifiant de la salle"), {
      target: { value: "6" },
    });
    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-15" } });
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "09:00" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "13:00" } });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    expect(apiClient.post).toHaveBeenCalledWith(
      "/suivi/reservations",
      expect.objectContaining({
        clientEmail: "client@calmaspace.com",
        salleId: 6,
        heureDebut: "09:00",
        heureFin: "13:00",
      })
    );
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "La durée maximale d'une réservation est de 2 h."
    );
  });

  it("affiche le message de chevauchement (409) sans réinitialiser le créneau saisi (US5.3 CA1)", async () => {
    apiClient.post.mockRejectedValue({
      response: {
        status: 409,
        data: {
          error: "La salle Salle Orion est déjà réservée de 10:00 à 12:00 "
            + "(battement de 15 min inclus : indisponible jusqu'à 12:15).",
        },
      },
    });

    render(<ReservationForm salleId={6} />);

    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-15" } });
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "10:05" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "12:00" } });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    const alerte = await screen.findByRole("alert");
    expect(alerte).toHaveTextContent(
      "La salle Salle Orion est déjà réservée de 10:00 à 12:00"
    );
    expect(alerte).toHaveTextContent("battement de 15 min");

    // Le client peut corriger son créneau sans tout ressaisir : les champs ne sont pas vidés.
    expect(screen.getByLabelText("Date")).toHaveValue("2026-12-15");
    expect(screen.getByLabelText("Heure de début")).toHaveValue("10:05");
    expect(screen.getByLabelText("Heure de fin")).toHaveValue("12:00");
  });

  it("affiche le récapitulatif complet avec salle, date, créneau, nature et prix après confirmation", async () => {
    apiClient.post.mockResolvedValue({
      data: {
        id: 10,
        salleId: 6,
        salleNom: "Salle Zen",
        date: "2026-12-20",
        heureDebut: "09:00:00",
        heureFin: "11:00:00",
        nature: "REUNION",
        libelleNature: "Réunion",
        payee: false,
        prix: 50,
      },
    });

    render(<ReservationForm salleId={6} />);

    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-20" } });
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "09:00" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "11:00" } });
    fireEvent.change(screen.getByLabelText("Nature de la réservation"), {
      target: { value: "REUNION" },
    });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    const recap = await screen.findByRole("status", { name: "Récapitulatif de la réservation" });
    expect(recap).toHaveTextContent("Salle Zen");
    expect(recap).toHaveTextContent("20/12/2026");
    expect(recap).toHaveTextContent("09:00 - 11:00");
    expect(recap).toHaveTextContent("Réunion");
    expect(recap).toHaveTextContent("50 DT");
  });

  // ---------- US5.4 : réservation de groupe ----------

  function remplirCreneau() {
    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-20" } });
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "09:00" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "11:00" } });
  }

  it.each(["0", "-2", "2.5", ""])(
    "bloque côté formulaire un nombre de participants invalide (%s) (US5.4 CA3)",
    (valeur) => {
      render(<ReservationForm salleId={6} />);
      remplirCreneau();
      fireEvent.change(screen.getByLabelText("Nombre de participants"), { target: { value: valeur } });

      // fireEvent.submit contourne la validation native du navigateur (min/step/required)
      // pour vérifier le garde-fou JavaScript du formulaire.
      fireEvent.submit(screen.getByRole("button", { name: "Confirmer la réservation" }).closest("form"));

      expect(apiClient.post).not.toHaveBeenCalled();
      expect(screen.getByRole("alert")).toHaveTextContent(
        "Le nombre de participants doit être un entier supérieur ou égal à 1."
      );
    }
  );

  it("déclare le champ comme entier >= 1 pour la validation native du navigateur (US5.4 CA1 + CA3)", () => {
    render(<ReservationForm salleId={6} />);
    const champ = screen.getByLabelText("Nombre de participants");
    expect(champ).toHaveAttribute("type", "number");
    expect(champ).toHaveAttribute("min", "1");
    expect(champ).toHaveAttribute("step", "1");
    expect(champ).toBeRequired();
  });

  it("envoie le nombre de participants et l'affiche dans le récapitulatif (US5.4 CA1 + CA4)", async () => {
    apiClient.post.mockResolvedValue({
      data: {
        id: 11,
        salleId: 6,
        salleNom: "Salle Zen",
        date: "2026-12-20",
        heureDebut: "09:00:00",
        heureFin: "11:00:00",
        nature: "FORMATION_GROUPE",
        libelleNature: "Formation de groupe",
        nombrePersonnes: 6,
        payee: false,
        prix: 50,
      },
    });

    render(<ReservationForm salleId={6} />);
    remplirCreneau();
    fireEvent.change(screen.getByLabelText("Nombre de participants"), { target: { value: "6" } });
    fireEvent.change(screen.getByLabelText("Nature de la réservation"), {
      target: { value: "FORMATION_GROUPE" },
    });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    expect(apiClient.post).toHaveBeenCalledWith(
      "/reservations",
      expect.objectContaining({ nombrePersonnes: 6, nature: "FORMATION_GROUPE" })
    );
    const recap = await screen.findByRole("status", { name: "Récapitulatif de la réservation" });
    expect(recap).toHaveTextContent("Participants : 6");
  });

  it("affiche le refus du serveur quand le groupe dépasse la capacité (US5.4 CA2)", async () => {
    apiClient.post.mockRejectedValue({
      response: {
        status: 400,
        data: {
          error: "Le nombre de participants (9) dépasse la capacité de la salle Salle Zen : 8 personnes maximum.",
        },
      },
    });

    render(<ReservationForm salleId={6} />);
    remplirCreneau();
    fireEvent.change(screen.getByLabelText("Nombre de participants"), { target: { value: "9" } });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    const alerte = await screen.findByRole("alert");
    expect(alerte).toHaveTextContent("8 personnes maximum");
    // Le client peut corriger le nombre sans tout ressaisir
    expect(screen.getByLabelText("Nombre de participants")).toHaveValue(9);
  });

  // ---------- Type de salle / type de réservation ----------

  // Récupère les libellés affichés dans la liste « Nature de la réservation »
  const optionsAffichees = () =>
    Array.from(screen.getByLabelText("Nature de la réservation").options).map((o) => o.textContent);

  it("ne propose que les types de réservation possibles pour un box individuel", () => {
    render(<ReservationForm salleId={6} typeSalle="Box individuel" />);

    expect(optionsAffichees()).toEqual(["Révision personnelle", "Tâche personnelle"]);
  });

  it("présélectionne « Réunion » dans une salle de réunion (la révision n'y est pas possible)", () => {
    render(<ReservationForm salleId={6} typeSalle="Salle de réunion" />);

    expect(optionsAffichees()).toEqual(["Réunion"]);
    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("REUNION");
  });

  it("ne propose que « Formation de groupe » dans une salle de formation", () => {
    render(<ReservationForm salleId={6} typeSalle="Salle de formation" />);

    expect(optionsAffichees()).toEqual(["Formation de groupe"]);
    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("FORMATION_GROUPE");
  });

  it("propose les 4 types dans une salle de groupe", () => {
    render(<ReservationForm salleId={6} typeSalle="Salle de groupe" />);

    expect(optionsAffichees()).toHaveLength(4);
  });

  it("propose tous les types quand le type de salle est inconnu (mode agent) : le serveur tranche", () => {
    render(<ReservationForm isAgentMode />);

    expect(optionsAffichees()).toHaveLength(4);
  });

  // ---------- Message de succès en vert ----------

  const reponseOk = {
    data: {
      id: 11, salleId: 6, salleNom: "Salle Zen", date: "2026-12-20",
      heureDebut: "09:00:00", heureFin: "11:00:00", nombrePersonnes: 1,
      nature: "REVISION_PERSONNELLE", libelleNature: "Révision personnelle", payee: false, prix: 20,
    },
  };

  it("affiche un message de succès en vert quand la réservation est faite", async () => {
    apiClient.post.mockResolvedValue(reponseOk);
    render(<ReservationForm salleId={6} />);
    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-20" } });

    // Avant l'envoi : pas de message
    expect(screen.queryByText(/bien été enregistrée/)).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    const message = await screen.findByText("Votre réservation a bien été enregistrée.");
    expect(message).toHaveClass("success");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("n'affiche pas le message de succès quand le serveur refuse la réservation", async () => {
    apiClient.post.mockRejectedValue({ response: { data: { error: "Créneau déjà réservé." } } });
    render(<ReservationForm salleId={6} />);
    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-20" } });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Créneau déjà réservé.");
    expect(screen.queryByText(/bien été enregistrée/)).not.toBeInTheDocument();
  });

  it("en mode agent, le message de succès indique le client concerné", async () => {
    apiClient.post.mockResolvedValue(reponseOk);
    render(<ReservationForm isAgentMode />);
    fireEvent.change(screen.getByLabelText("Email du client"), { target: { value: "client@calmaspace.com" } });
    fireEvent.change(screen.getByLabelText("Identifiant de la salle"), { target: { value: "6" } });
    fireEvent.change(screen.getByLabelText("Date"), { target: { value: "2026-12-20" } });

    fireEvent.click(screen.getByRole("button", { name: "Confirmer la réservation" }));

    expect(
      await screen.findByText("La réservation a bien été enregistrée pour client@calmaspace.com.")
    ).toHaveClass("success");
  });

  // ---------- US5.9 : changement de salle en modification ----------

  it("en modification, changer de salle réadapte la nature si elle n'est plus possible", () => {
    const salles = [
      { id: 4, nom: "Salle Horizon", type: "Salle de réunion", capacite: 8 },
      { id: 5, nom: "Box Solo", type: "Box individuel", capacite: 1 },
    ];
    const reservation = {
      id: 1, salleId: 4, date: "2030-01-15", heureDebut: "14:00:00", heureFin: "16:00:00",
      nombrePersonnes: 1, nature: "REUNION",
    };
    render(<ReservationForm reservation={reservation} salles={salles} />);

    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("REUNION");

    // Une réunion n'est pas possible dans un box : la nature passe à la première possible
    fireEvent.change(screen.getByLabelText("Salle"), { target: { value: "5" } });

    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("REVISION_PERSONNELLE");
    expect(optionsAffichees()).toEqual(["Révision personnelle", "Tâche personnelle"]);
  });

  // ---------- US6.2 (GDS-176) : prix avant de confirmer ----------

  function encadrePrix() {
    return screen.getByRole("region", { name: "Prix estimé" });
  }

  it("affiche le prix et le détail du calcul avant le bouton de confirmation (CA1, CA3)", async () => {
    render(<ReservationForm salleId={4} typeSalle="Salle de réunion" />);
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "09:00" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "10:30" } });

    expect(await within(encadrePrix()).findByText("Prix estimé : 45 DT")).toBeInTheDocument();
    expect(within(encadrePrix()).getByText("1 h 30 × 30 DT/h = 45 DT")).toBeInTheDocument();
    expect(apiClient.get).toHaveBeenLastCalledWith("/reservations/estimation-prix", {
      params: { salleId: "4", heureDebut: "09:00", heureFin: "10:30" },
    });
    // L'encadré est placé avant le bouton « Confirmer la réservation »
    const bouton = screen.getByRole("button", { name: "Confirmer la réservation" });
    expect(encadrePrix().compareDocumentPosition(bouton) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it("met le prix à jour quand les horaires changent (CA1)", async () => {
    render(<ReservationForm salleId={4} />);
    expect(await within(encadrePrix()).findByText("Prix estimé : 45 DT")).toBeInTheDocument();

    apiClient.get.mockResolvedValue({ data: { ...estimation45, dureeMinutes: 60, prix: 30 } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "10:00" } });

    expect(await within(encadrePrix()).findByText("Prix estimé : 30 DT")).toBeInTheDocument();
    expect(within(encadrePrix()).getByText("1 h × 30 DT/h = 30 DT")).toBeInTheDocument();
    expect(apiClient.get).toHaveBeenLastCalledWith("/reservations/estimation-prix", {
      params: { salleId: "4", heureDebut: "09:00", heureFin: "10:00" },
    });
  });

  it("précise quand le plafond journalier s'applique (CA3)", async () => {
    apiClient.get.mockResolvedValue({
      data: { ...estimation45, dureeMinutes: 120, tarifJournalier: 40, prix: 40, plafondJournalierApplique: true },
    });
    render(<ReservationForm salleId={4} />);

    expect(await within(encadrePrix()).findByText("Prix estimé : 40 DT")).toBeInTheDocument();
    expect(within(encadrePrix()).getByText("2 h × 30 DT/h, plafonné au tarif journalier de 40 DT")).toBeInTheDocument();
  });

  it("créneau invalide : pas de prix ni d'appel au serveur, un message explique pourquoi (CA5)", async () => {
    render(<ReservationForm salleId={4} />);
    fireEvent.change(screen.getByLabelText("Heure de début"), { target: { value: "14:00" } });
    fireEvent.change(screen.getByLabelText("Heure de fin"), { target: { value: "13:00" } });

    expect(within(encadrePrix()).getByText(/Choisissez une heure de fin après l.heure de début/)).toBeInTheDocument();
    await new Promise((r) => setTimeout(r, 400)); // plus que le délai d'attente (300 ms)
    expect(within(encadrePrix()).queryByText(/DT/)).not.toBeInTheDocument();
    // Le créneau a changé avant la fin du délai d'attente : aucun appel n'est parti
    expect(apiClient.get).not.toHaveBeenCalled();
  });

  it("aucun tarif configuré : affiche le message du serveur, jamais « 0 DT » (CA5)", async () => {
    apiClient.get.mockRejectedValue({
      response: { status: 404, data: { error: "Aucun tarif n'est configuré pour les salles de type « Box individuel »." } },
    });
    render(<ReservationForm salleId={6} />);

    expect(await within(encadrePrix()).findByText(/Aucun tarif n'est configuré/)).toBeInTheDocument();
    expect(within(encadrePrix()).queryByText(/DT/)).not.toBeInTheDocument();
  });

  it("pas d'estimation du prix pour l'agent de suivi", async () => {
    render(<ReservationForm isAgentMode />);

    expect(screen.queryByRole("region", { name: "Prix estimé" })).not.toBeInTheDocument();
    await new Promise((r) => setTimeout(r, 400));
    expect(apiClient.get).not.toHaveBeenCalled();
  });

  it("formatDuree et formatMontant", () => {
    expect(formatDuree(90)).toBe("1 h 30");
    expect(formatDuree(120)).toBe("2 h");
    expect(formatDuree(45)).toBe("45 min");
    expect(formatDuree(65)).toBe("1 h 05");
    expect(formatMontant(45)).toBe("45 DT");
  });

  // ---------- Modification d'une réservation dont la nature n'est plus possible dans sa salle ----------

  // Exemple réel : « Formation de groupe » dans une salle de réunion (créée avant la règle du type de salle)
  const sallesModif = [
    { id: 7, nom: "revision", type: "Salle de réunion", capacite: 14 },
    { id: 8, nom: "Atelier", type: "Salle de formation", capacite: 20 },
  ];
  const formationEnSalleDeReunion = {
    id: 30, salleId: 7, date: "2030-12-05", heureDebut: "09:00:00", heureFin: "11:00:00",
    nombrePersonnes: 12, nature: "FORMATION_GROUPE",
  };

  it("nature d'origine impossible dans la salle : la nature affichée est celle envoyée, avec un message", async () => {
    apiClient.put.mockResolvedValue({ data: { ...formationEnSalleDeReunion, nature: "REUNION", prix: 60 } });
    render(<ReservationForm reservation={formationEnSalleDeReunion} salles={sallesModif} />);

    // Seule « Réunion » est proposée, et c'est bien la valeur du formulaire
    expect(optionsAffichees()).toEqual(["Réunion"]);
    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("REUNION");
    expect(screen.getByRole("note")).toHaveTextContent(
      "La nature d'origine « Formation de groupe » n'est pas possible dans cette salle : « Réunion » est sélectionnée à la place."
    );

    fireEvent.click(screen.getByRole("button", { name: "Enregistrer les modifications" }));

    // Avant la correction : nature « FORMATION_GROUPE » envoyée -> refus du serveur
    await screen.findByText("Votre réservation a bien été modifiée.");
    expect(apiClient.put).toHaveBeenCalledWith("/reservations/30", expect.objectContaining({ nature: "REUNION" }));
  });

  it("changer pour une salle où la nature d'origine est possible : le client peut la choisir", async () => {
    apiClient.put.mockResolvedValue({ data: { ...formationEnSalleDeReunion, salleId: 8, prix: 100 } });
    render(<ReservationForm reservation={formationEnSalleDeReunion} salles={sallesModif} />);

    fireEvent.change(screen.getByLabelText("Salle"), { target: { value: "8" } });
    // En salle de formation, seule « Formation de groupe » est possible
    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("FORMATION_GROUPE");
    expect(screen.queryByRole("note")).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "Enregistrer les modifications" }));
    await screen.findByText("Votre réservation a bien été modifiée.");
    expect(apiClient.put).toHaveBeenCalledWith("/reservations/30",
      expect.objectContaining({ salleId: 8, nature: "FORMATION_GROUPE" }));
  });

  it("nature d'origine possible dans la salle : aucun message, elle est conservée", () => {
    render(<ReservationForm reservation={{ ...formationEnSalleDeReunion, nature: "REUNION" }} salles={sallesModif} />);

    expect(screen.getByLabelText("Nature de la réservation")).toHaveValue("REUNION");
    expect(screen.queryByRole("note")).not.toBeInTheDocument();
  });
});
