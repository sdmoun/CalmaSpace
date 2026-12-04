import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import apiClient from "../api/client";
import ReservationForm from "./ReservationForm";

vi.mock("../api/client", () => ({
  default: { post: vi.fn() },
}));

describe("ReservationForm", () => {
  beforeEach(() => {
    vi.clearAllMocks();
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
});
