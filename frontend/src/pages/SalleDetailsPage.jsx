import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm from "../components/ReservationForm";

export default function SalleDetailsPage() {
  const { id } = useParams();
  const [salle, setSalle] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    apiClient
      .get(`/salles/${id}/details`)
      .then(({ data }) => {
        if (!cancelled) {
          if (!data?.tarif) {
            setError("Les détails reçus sont incomplets. Redémarrez le backend pour charger les tarifs.");
          } else {
            setSalle(data);
          }
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(
            !err.response
              ? "Le serveur ne répond pas. Vérifiez que le backend est démarré."
              : err.response.status === 404
                ? "Cette salle n’est plus disponible."
                : err.response.data?.error || "Impossible de charger les détails de cette salle."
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
  }, [id]);

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <p>
          <Link to="/recherche-salles">Retour à la recherche</Link>
          {salle && (
            <>
              {" · "}
              <Link to={`/occupation-salles?salleId=${salle.id}`}>Voir l&apos;occupation sur une journée</Link>
            </>
          )}
        </p>

        {loading && <p role="status">Chargement des détails de la salle…</p>}

        {!loading && error && (
          <section className="not-found-box" aria-labelledby="room-details-error-title">
            <h1 id="room-details-error-title">Salle indisponible</h1>
            <p className="error" role="alert">{error}</p>
            <Link to="/recherche-salles">Rechercher une autre salle</Link>
          </section>
        )}

        {!loading && !error && salle && (
          <>
            <div className="salles-header">
              <div>
                <h1>{salle.nom}</h1>
                <p className="subtitle">Détails de la salle</p>
              </div>
            </div>

            <section className="room-details-card" aria-label={`Détails de ${salle.nom}`}>
              <dl className="room-details-grid">
                <div className="room-details-item">
                  <dt>Type de salle</dt>
                  <dd>{salle.type}</dd>
                </div>
                <div className="room-details-item">
                  <dt>Capacité</dt>
                  <dd>{salle.capacite} {salle.capacite > 1 ? "personnes" : "personne"}</dd>
                </div>
              </dl>

              <div>
                <h2>Équipements</h2>
                {salle.equipements?.length > 0 ? (
                  <ul className="equipement-badges" aria-label="Liste des équipements">
                    {salle.equipements.map((equipement) => (
                      <li className="equipement-badge" key={equipement}>{equipement}</li>
                    ))}
                  </ul>
                ) : (
                  <p>Aucun équipement enregistré pour cette salle.</p>
                )}
              </div>

              <div className="room-tariffs" aria-label="Tarifs de la salle">
                <h2>Tarifs définis pour ce type de salle</h2>
                <p>
                  <strong>{Number(salle.tarif.tarifHoraire).toLocaleString("fr-TN")} DT</strong>
                  <span> par heure</span>
                </p>
                <p>
                  <strong>{Number(salle.tarif.tarifJournalier).toLocaleString("fr-TN")} DT</strong>
                  <span> par journée</span>
                </p>
              </div>
            </section>

            <section style={{ marginTop: "1.5rem" }}>
              <ReservationForm salleId={salle.id} typeSalle={salle.type} />
            </section>
          </>
        )}
      </main>
    </>
  );
}
