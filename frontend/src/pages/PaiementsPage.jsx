import { useCallback, useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

const MODES_PAIEMENT = ["ESPECES", "CARTE"];

function afficherMontant(montant) {
  return `${Number(montant).toFixed(3)} TND`;
}

function afficherDate(date) {
  return new Intl.DateTimeFormat("fr-TN", { dateStyle: "long" }).format(new Date(`${date}T00:00:00`));
}

function afficherDateEmission(dateEmission) {
  return new Intl.DateTimeFormat("fr-TN", { dateStyle: "long", timeStyle: "short" }).format(new Date(dateEmission));
}

function dateLocaleAujourdhui() {
  const maintenant = new Date();
  const mois = String(maintenant.getMonth() + 1).padStart(2, "0");
  const jour = String(maintenant.getDate()).padStart(2, "0");
  return `${maintenant.getFullYear()}-${mois}-${jour}`;
}

export default function PaiementsPage() {
  const [reservations, setReservations] = useState([]);
  const [dateSelectionnee, setDateSelectionnee] = useState(dateLocaleAujourdhui);
  const [recus, setRecus] = useState([]);
  const [reservationId, setReservationId] = useState("");
  const [montant, setMontant] = useState("");
  const [modePaiement, setModePaiement] = useState(MODES_PAIEMENT[0]);
  const [recuAffiche, setRecuAffiche] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const chargerDonnees = useCallback(async () => {
    const [reservationsResponse, recusResponse] = await Promise.all([
      apiClient.get("/paiements/a-effectuer"),
      apiClient.get("/paiements/recus"),
    ]);
    setReservations(reservationsResponse.data);
    setRecus(recusResponse.data);
  }, []);

  const reservationsPourDate = reservations.filter((reservation) => reservation.date === dateSelectionnee);

  useEffect(() => {
    chargerDonnees()
      .catch((err) => setError(err.response?.data?.message || err.response?.data?.error || "Impossible de charger les paiements."))
      .finally(() => setLoading(false));
  }, [chargerDonnees]);

  const enregistrerPaiement = async (event) => {
    event.preventDefault();
    if (!reservationId) {
      setError("Sélectionnez une réservation à payer.");
      return;
    }
    setSaving(true);
    setError("");
    setMessage("");
    try {
      const { data } = await apiClient.post("/paiements", {
        reservationId: Number(reservationId),
        montant,
        modePaiement,
      });
      setRecuAffiche(data);
      setMessage(`Paiement enregistré. Le reçu ${data.numero} a été émis.`);
      setReservationId("");
      setMontant("");
      await chargerDonnees();
    } catch (err) {
      setError(err.response?.data?.message || err.response?.data?.error || "Impossible d'enregistrer le paiement.");
    } finally {
      setSaving(false);
    }
  };

  const afficherRecu = async (id) => {
    setError("");
    try {
      const { data } = await apiClient.get(`/paiements/recus/${id}`);
      setRecuAffiche(data);
    } catch (err) {
      setError(err.response?.data?.message || err.response?.data?.error || "Impossible de charger ce reçu.");
    }
  };

  return (
    <>
      <Navbar />
      <div className="page page-wide payments-page">
        <h1>Paiements</h1>
        {message && <p className="info" role="status">{message}</p>}
        {error && <p className="error" role="alert">{error}</p>}
        {loading && <p>Chargement des paiements...</p>}

        {!loading && !error && <section className="payment-form-section">
          <h2>Réservations à régler</h2>
          <label>
            Date des réservations
            <input
              type="date"
              value={dateSelectionnee}
              onChange={(event) => setDateSelectionnee(event.target.value)}
            />
          </label>
          {reservationsPourDate.length === 0 ? (
            <p className="empty-state" role="status">
              {dateSelectionnee === dateLocaleAujourdhui()
                ? "Toutes les réservations du jour sont payées."
                : "Aucune réservation impayée pour cette date."}
            </p>
          ) : (
            <div className="table-wrapper">
              <table className="salles-table">
                <thead><tr><th>Client</th><th>Salle</th><th>Créneau</th><th>Montant dû</th></tr></thead>
                <tbody>{reservationsPourDate.map((reservation) => (
                  <tr key={reservation.reservationId}>
                    <th scope="row">{reservation.clientNom}</th>
                    <td>{reservation.salleNom}</td>
                    <td>{reservation.heureDebut.slice(0, 5)}–{reservation.heureFin.slice(0, 5)}</td>
                    <td>{afficherMontant(reservation.montant)}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </section>}

        {!loading && !error && <section className="payment-form-section">
          <h2>Enregistrer un paiement</h2>
          {reservations.length === 0 ? <p className="empty-state">Aucune réservation confirmée en attente de paiement.</p> : (
            <form className="profile-form" onSubmit={enregistrerPaiement}>
              <label>
                Réservation
                <select value={reservationId} onChange={(event) => {
                  const id = event.target.value;
                  const selected = reservations.find((item) => String(item.reservationId) === id);
                  setReservationId(id);
                  setMontant(selected ? Number(selected.montant).toFixed(3) : "");
                }} required>
                  <option value="">Choisir une réservation</option>
                  {reservations.map((reservation) => <option key={reservation.reservationId} value={reservation.reservationId}>
                    {reservation.clientNom} · {reservation.salleNom} · {afficherDate(reservation.date)} {reservation.heureDebut}–{reservation.heureFin} · {afficherMontant(reservation.montant)}
                  </option>)}
                </select>
              </label>
              <label>
                Montant payé (TND)
                <input type="number" min="0.001" step="0.001" value={montant}
                  onChange={(event) => setMontant(event.target.value)} required />
              </label>
              <label>
                Mode de paiement
                <select value={modePaiement} onChange={(event) => setModePaiement(event.target.value)}>
                  {MODES_PAIEMENT.map((mode) => <option key={mode} value={mode}>
                    {mode === "ESPECES" ? "Espèces" : "Carte bancaire"}
                  </option>)}
                </select>
              </label>
              <button type="submit" disabled={saving}>{saving ? "Enregistrement..." : "Enregistrer et émettre le reçu"}</button>
            </form>
          )}
        </section>}

        {!loading && !error && <section className="receipts-list-section">
          <h2>Reçus émis</h2>
          {recus.length === 0 ? <p className="empty-state">Aucun reçu émis.</p> : (
            <div className="table-wrapper"><table className="salles-table">
              <thead><tr><th>Numéro</th><th>Date d’émission</th><th>Client</th><th>Montant</th><th>Action</th></tr></thead>
              <tbody>{recus.map((recu) => <tr key={recu.id}>
                <td>{recu.numero}</td><td>{afficherDateEmission(recu.dateEmission)}</td>
                <td>{recu.clientNom}</td><td>{afficherMontant(recu.montant)}</td>
                <td><button type="button" className="btn-secondary" onClick={() => afficherRecu(recu.id)}>Afficher</button></td>
              </tr>)}</tbody>
            </table></div>
          )}
        </section>}

        {recuAffiche && <section className="receipt-section" aria-label="Reçu de paiement">
          <div className="receipt-actions no-print">
            <h2>Reçu de paiement</h2>
            <div className="form-actions">
              <button type="button" onClick={() => window.print()}>Imprimer</button>
              <button type="button" className="btn-secondary" onClick={() => setRecuAffiche(null)}>Fermer</button>
            </div>
          </div>
          <article className="receipt-paper">
            <header><h1>CalmaSpace</h1><h2>Reçu de paiement</h2></header>
            <p><strong>Numéro :</strong> {recuAffiche.numero}</p>
            <p><strong>Date d’émission :</strong> {afficherDateEmission(recuAffiche.dateEmission)}</p>
            <hr />
            <p><strong>Client :</strong> {recuAffiche.clientNom}</p>
            <p><strong>Email :</strong> {recuAffiche.clientEmail}</p>
            <p><strong>Salle :</strong> {recuAffiche.salleNom}</p>
            <p><strong>Créneau :</strong> {afficherDate(recuAffiche.dateReservation)}, {recuAffiche.heureDebut}–{recuAffiche.heureFin}</p>
            <p><strong>Montant payé :</strong> {afficherMontant(recuAffiche.montant)}</p>
            <p><strong>Mode de paiement :</strong> {recuAffiche.modePaiement}</p>
            <footer>Merci pour votre paiement.</footer>
          </article>
        </section>}
      </div>
    </>
  );
}
