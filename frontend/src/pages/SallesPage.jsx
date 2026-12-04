import { Fragment, useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function SallesPage() {
  const [salles, setSalles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [statusBusyId, setStatusBusyId] = useState(null);
  const [expandedSalleId, setExpandedSalleId] = useState(null);
  const [reservationsFutures, setReservationsFutures] = useState({});
  const [loadingReservationsId, setLoadingReservationsId] = useState(null);

  const location = useLocation();
  const navigate = useNavigate();
  const [successMessage, setSuccessMessage] = useState(
    () => location.state?.successMessage || ""
  );

  useEffect(() => {
    // Nettoie l'état de navigation après lecture pour éviter de réafficher le message au rafraîchissement
    if (location.state?.successMessage) {
      navigate(location.pathname, { replace: true, state: {} });
    }
  }, [location.pathname, location.state, navigate]);

  useEffect(() => {
    let cancelled = false;

    // Chargement initial des salles réservées au gérant
    apiClient
      .get("/salles")
      .then(({ data }) => {
        if (!cancelled) {
          setSalles(data);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(
            err.response?.data?.message ||
              err.response?.data?.error ||
              "Impossible de charger la liste des salles."
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  const changerStatut = async (salle) => {
    const active = !salle.active;
    setStatusBusyId(salle.id);
    setError("");
    setSuccessMessage("");
    try {
      let response;
      try {
        response = await apiClient.patch(`/salles/${salle.id}/statut`, {
          active,
          confirmerReservationsFutures: false,
        });
      } catch (err) {
        if (active || err.response?.status !== 409) throw err;
        const reservations = err.response.data?.reservationsFutures || [];
        setReservationsFutures((current) => ({ ...current, [salle.id]: reservations }));
        const details = reservations.map((reservation) =>
          `• ${reservation.date} ${reservation.heureDebut}–${reservation.heureFin} : ${reservation.client} (${reservation.email})`
        ).join("\n");
        const confirmation = window.confirm(
          `${salle.nom} a ${reservations.length} réservation(s) future(s) confirmée(s) :\n\n${details}\n\nElles resteront enregistrées. Confirmer la désactivation de la salle ?`
        );
        if (!confirmation) return;
        response = await apiClient.patch(`/salles/${salle.id}/statut`, {
          active: false,
          confirmerReservationsFutures: true,
        });
      }
      setSalles((current) => current.map((item) =>
        item.id === salle.id ? { ...item, active: response.data.active } : item
      ));
      setSuccessMessage(response.data.active ? "Salle réactivée." : "Salle désactivée.");
    } catch (err) {
      setError(err.response?.data?.message || err.response?.data?.error ||
        (err.response?.status ? `Impossible de modifier le statut (erreur ${err.response.status}).` : "Impossible de joindre le serveur."));
    } finally {
      setStatusBusyId(null);
    }
  };

  const afficherReservationsFutures = async (salle) => {
    if (expandedSalleId === salle.id) {
      setExpandedSalleId(null);
      return;
    }
    setExpandedSalleId(salle.id);
    setLoadingReservationsId(salle.id);
    try {
      const { data } = await apiClient.get(`/salles/${salle.id}/reservations-futures`);
      setReservationsFutures((current) => ({ ...current, [salle.id]: data }));
    } catch (err) {
      setError(err.response?.data?.message || err.response?.data?.error || "Impossible de charger les réservations futures.");
    } finally {
      setLoadingReservationsId(null);
    }
  };

  return (
    <>
      <Navbar />
      <div className="page page-wide">
        <div className="salles-header">
          <h1>Gestion des salles</h1>
          <button type="button" onClick={() => navigate("/salles/nouvelle")}>
            Ajouter une salle
          </button>
        </div>

        {/* role="status" : les lecteurs d'écran annoncent le message de succès */}
        {successMessage && (
          <p className="info" role="status">
            {successMessage}
          </p>
        )}

        {loading && <p>Chargement des salles...</p>}

        {!loading && error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}

        {!loading && !error && salles.length === 0 && (
          <p className="empty-state">Aucune salle enregistrée</p>
        )}

        {!loading && !error && salles.length > 0 && (
          <div className="table-wrapper">
            <table className="salles-table">
              <thead>
                <tr>
                  <th>Nom</th>
                  <th>Type</th>
                  <th>Capacité</th>
                  <th>Équipements</th>
                  <th>Statut</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {salles.map((salle) => (
                  <Fragment key={salle.id}>
                  <tr>
                    <td>{salle.nom}</td>
                    <td>{salle.type}</td>
                    <td>{salle.capacite}</td>
                    <td>
                      {salle.equipements && salle.equipements.length > 0
                        ? salle.equipements.join(", ")
                        : "Aucun"}
                    </td>
                    <td>
                      <span
                        className={
                          salle.active
                            ? "status-badge status-active"
                            : "status-badge status-inactive"
                        }
                      >
                        {salle.active ? "Active" : "Désactivée"}
                      </span>
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn-secondary"
                        onClick={() => {
                          setSuccessMessage("");
                          navigate(`/salles/${salle.id}/modifier`);
                        }}
                      >
                        Modifier
                      </button>
                      <button
                        type="button"
                        className={salle.active ? "btn-danger" : "btn-secondary"}
                        disabled={statusBusyId === salle.id}
                        onClick={() => changerStatut(salle)}
                      >
                        {statusBusyId === salle.id ? "Mise à jour..." : salle.active ? "Désactiver" : "Réactiver"}
                      </button>
                      <button type="button" className="btn-secondary" onClick={() => afficherReservationsFutures(salle)}>
                        Réservations futures
                      </button>
                    </td>
                  </tr>
                  {expandedSalleId === salle.id && <tr><td colSpan="6">
                    {loadingReservationsId === salle.id ? "Chargement des réservations..." :
                      (reservationsFutures[salle.id] || []).length === 0 ? "Aucune réservation future confirmée." :
                        <div><strong>Réservations futures confirmées</strong><ul className="reservation-list">
                          {reservationsFutures[salle.id].map((reservation) => <li key={reservation.id}>
                            {reservation.date} {reservation.heureDebut}–{reservation.heureFin} · {reservation.client} ({reservation.email}) · {reservation.nombrePersonnes} personne(s)
                          </li>)}
                        </ul></div>}
                  </td></tr>}
                  </Fragment>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
