import { useEffect, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function SallesPage() {
  const [salles, setSalles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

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
                  <tr key={salle.id}>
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
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </>
  );
}
