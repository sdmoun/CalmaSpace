import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

const STATUT_CONFIG = {
  LIBRE: { label: "Libre", badgeClass: "status-active", rowClass: "occupation-libre" },
  OCCUPE: { label: "Occupé", badgeClass: "status-unpaid", rowClass: "occupation-occupe" },
  INDISPONIBLE_HORS_OUVERTURE: {
    label: "Hors ouverture",
    badgeClass: "status-inactive",
    rowClass: "occupation-hors-ouverture",
  },
};

function todayIso() {
  return new Date().toISOString().slice(0, 10);
}

function formatTime(timeStr) {
  if (!timeStr) return "-";
  return timeStr.slice(0, 5);
}

export default function OccupationSallePage() {
  const [searchParams] = useSearchParams();
  const initialSalleId = searchParams.get("salleId") || "";

  const [salles, setSalles] = useState([]);
  const [selectedSalleId, setSelectedSalleId] = useState(initialSalleId);
  const [date, setDate] = useState(todayIso());
  const [occupation, setOccupation] = useState(null);
  const [loadingSalles, setLoadingSalles] = useState(true);
  const [loadingOccupation, setLoadingOccupation] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    apiClient.get("/salles/actives")
      .then(({ data }) => {
        const list = Array.isArray(data) ? data : [];
        setSalles(list);
        if (list.length > 0) {
          setSelectedSalleId((current) => {
            if (current && list.some((s) => String(s.id) === String(current))) {
              return String(current);
            }
            return String(list[0].id);
          });
        }
      })
      .catch((err) => {
        setError(err.response?.data?.error || "Impossible de charger la liste des salles.");
      })
      .finally(() => setLoadingSalles(false));
  }, []);

  useEffect(() => {
    if (!selectedSalleId || !date) {
      return;
    }

    setLoadingOccupation(true);
    setError("");
    apiClient.get(`/salles/${selectedSalleId}/occupation`, { params: { date } })
      .then(({ data }) => setOccupation(data))
      .catch((err) => {
        setOccupation(null);
        setError(err.response?.data?.error || "Impossible de charger l'occupation de la salle.");
      })
      .finally(() => setLoadingOccupation(false));
  }, [selectedSalleId, date]);

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <div className="salles-header">
          <div>
            <h1>Occupation d&apos;une salle</h1>
            <p className="subtitle">
              Consultez les créneaux libres, occupés et hors ouverture sur une journée.
            </p>
          </div>
        </div>

        <section className="search-panel" aria-label="Choix de la salle et de la journée">
          <div className="search-grid">
            <label>
              Salle
              <select
                value={selectedSalleId}
                disabled={loadingSalles || salles.length === 0}
                onChange={(e) => setSelectedSalleId(e.target.value)}
              >
                {salles.length === 0 ? (
                  <option value="">Aucune salle active</option>
                ) : (
                  salles.map((salle) => (
                    <option key={salle.id} value={String(salle.id)}>
                      {salle.nom}
                    </option>
                  ))
                )}
              </select>
            </label>

            <label>
              Journée
              <input
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
              />
            </label>
          </div>
        </section>

        <div className="occupation-legend" aria-label="Légende des statuts">
          <span className="status-badge status-active">Libre</span>
          <span className="status-badge status-unpaid">Occupé</span>
          <span className="status-badge status-inactive">Hors ouverture</span>
        </div>

        {error && <p className="error" role="alert">{error}</p>}

        {(loadingSalles || loadingOccupation) && (
          <p role="status">Chargement de l&apos;occupation...</p>
        )}

        {!loadingSalles && salles.length === 0 && !error && (
          <p className="empty-state">Aucune salle disponible à consulter.</p>
        )}

        {!loadingOccupation && !error && occupation && (
          <section aria-label={`Occupation de ${occupation.salleNom}`}>
            <p className="subtitle">
              Horaires d&apos;ouverture du centre :{" "}
              <strong>
                {formatTime(occupation.heureOuverture)} - {formatTime(occupation.heureFermeture)}
              </strong>
            </p>
            <div className="table-wrapper">
              <table className="salles-table">
                <thead>
                  <tr>
                    <th>Créneau</th>
                    <th>Disponibilité</th>
                  </tr>
                </thead>
                <tbody>
                  {occupation.creneaux.map((creneau, index) => {
                    const config = STATUT_CONFIG[creneau.statut] || STATUT_CONFIG.INDISPONIBLE_HORS_OUVERTURE;
                    return (
                      <tr key={`${creneau.heureDebut}-${creneau.heureFin}-${index}`} className={config.rowClass}>
                        <th scope="row">
                          {formatTime(creneau.heureDebut)} - {formatTime(creneau.heureFin)}
                        </th>
                        <td>
                          <span className={`status-badge ${config.badgeClass}`}>
                            {config.label}
                          </span>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </section>
        )}
      </main>
    </>
  );
}
