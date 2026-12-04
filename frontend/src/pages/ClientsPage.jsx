import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function ClientsPage() {
  const [clients, setClients] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [busyId, setBusyId] = useState(null);
  const [historyClient, setHistoryClient] = useState(null);
  const [reservations, setReservations] = useState([]);
  const [historyError, setHistoryError] = useState("");

  useEffect(() => {
    apiClient.get("/clients")
      .then(({ data }) => setClients(Array.isArray(data) ? data : []))
      .catch((err) => setError(err.response?.data?.error || "Impossible de charger les clients."))
      .finally(() => setLoading(false));
  }, []);

  const desactiver = async (client) => {
    setBusyId(client.id);
    setError("");
    try {
      const { data } = await apiClient.patch(`/clients/${client.id}/desactivation`);
      setClients((current) => current.map((item) => item.id === data.id ? data : item));
    } catch (err) {
      setError(err.response?.data?.message || err.response?.data?.error ||
        (err.response?.status
          ? `Impossible de désactiver ce compte (erreur ${err.response.status}).`
          : "Impossible de joindre le serveur. Vérifiez que le backend est démarré."));
    } finally {
      setBusyId(null);
    }
  };

  const reactiver = async (client) => {
    setBusyId(client.id);
    setError("");
    try {
      const { data } = await apiClient.patch(`/clients/${client.id}/activation`);
      setClients((current) => current.map((item) => item.id === data.id ? data : item));
    } catch (err) {
      setError(err.response?.data?.message || err.response?.data?.error ||
        (err.response?.status
          ? `Impossible de réactiver ce compte (erreur ${err.response.status}).`
          : "Impossible de joindre le serveur. Vérifiez que le backend est démarré."));
    } finally {
      setBusyId(null);
    }
  };

  const consulterReservations = async (client) => {
    setHistoryClient(client);
    setReservations([]);
    setHistoryError("");
    try {
      const { data } = await apiClient.get(`/clients/${client.id}/reservations`);
      setReservations(data.reservations || []);
    } catch (err) {
      setHistoryError(err.response?.data?.error || "Impossible de charger les réservations.");
    }
  };

  return (
    <>
      <Navbar />
      <div className="page page-wide">
        <header className="salles-header">
          <div><h1>Clients</h1><p className="subtitle">Gestion des comptes et consultation des réservations</p></div>
        </header>
        {error && <p className="error" role="alert">{error}</p>}
        {loading && <p>Chargement des clients...</p>}
        {!loading && !error && clients.length === 0 && <p className="empty-state">Aucun client enregistré.</p>}
        {!loading && clients.length > 0 && (
          <div className="table-wrapper">
            <table className="salles-table">
              <thead><tr><th>Nom</th><th>Email</th><th>Profil</th><th>Statut</th><th>Actions</th></tr></thead>
              <tbody>{clients.map((client) => (
                <tr key={client.id}>
                  <td>{client.prenom} {client.nom}</td>
                  <td>{client.email}</td>
                  <td>{client.profil || "Client"}</td>
                  <td><span className={`status-badge ${client.active ? "status-active" : "status-inactive"}`}>
                    {client.active ? "Actif" : "Désactivé"}
                  </span></td>
                  <td className="client-actions">
                    <button type="button" className="btn-secondary" onClick={() => consulterReservations(client)}>Réservations</button>
                    {client.active && <button type="button" className="btn-danger" disabled={busyId === client.id} onClick={() => desactiver(client)}>
                      {busyId === client.id ? "Désactivation..." : "Désactiver"}
                    </button>}
                    {!client.active && <button type="button" disabled={busyId === client.id} onClick={() => reactiver(client)}>
                      {busyId === client.id ? "Réactivation..." : "Réactiver"}
                    </button>}
                  </td>
                </tr>
              ))}</tbody>
            </table>
          </div>
        )}
        {historyClient && (
          <section className="client-history">
            <div className="salles-header">
              <h2>Réservations de {historyClient.prenom} {historyClient.nom}</h2>
              <button type="button" className="btn-secondary" onClick={() => setHistoryClient(null)}>Fermer</button>
            </div>
            {historyError && <p className="error" role="alert">{historyError}</p>}
            {!historyError && reservations.length === 0 && <p className="empty-state">Aucune réservation enregistrée pour ce client.</p>}
            {reservations.length > 0 && <div className="table-wrapper"><table className="salles-table">
              <thead><tr><th>Salle</th><th>Date</th><th>Horaire</th><th>Personnes</th><th>Statut</th></tr></thead>
              <tbody>{reservations.map((r) => <tr key={r.id}><td>{r.salle}</td><td>{r.date}</td>
                <td>{r.heureDebut} – {r.heureFin}</td><td>{r.nombrePersonnes}</td><td>{r.statut}</td></tr>)}</tbody>
            </table></div>}
          </section>
        )}
      </div>
    </>
  );
}
