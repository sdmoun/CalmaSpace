import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

// Mêmes formats que le reçu de l'agent de paiement (PaiementsPage.jsx) et que le PDF
export function afficherMontant(montant) {
  return `${Number(montant).toFixed(3)} TND`;
}

function afficherDate(date) {
  return new Intl.DateTimeFormat("fr-TN", { dateStyle: "long" }).format(new Date(`${date}T00:00:00`));
}

function afficherDateHeure(dateHeure) {
  return new Intl.DateTimeFormat("fr-TN", { dateStyle: "long", timeStyle: "short" }).format(new Date(dateHeure));
}

function afficherHeure(heure) {
  return heure ? heure.slice(0, 5) : "-";
}

/**
 * Enregistre un fichier reçu du serveur (Blob) sur l'ordinateur du client :
 * on crée un lien temporaire vers le fichier et on « clique » dessus.
 */
function enregistrerFichier(blob, nomFichier) {
  const url = URL.createObjectURL(blob);
  const lien = document.createElement("a");
  lien.href = url;
  lien.download = nomFichier;
  document.body.appendChild(lien);
  lien.click();
  lien.remove();
  URL.revokeObjectURL(url);
}

/**
 * US6.6 : historique des paiements du client et ses reçus (affichage, impression, PDF).
 */
export default function MesPaiementsPage() {
  const [donnees, setDonnees] = useState({ totalPaye: 0, lignes: [] });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [recuAffiche, setRecuAffiche] = useState(null);
  const [erreurRecu, setErreurRecu] = useState("");

  useEffect(() => {
    apiClient.get("/reservations/me/paiements")
      .then(({ data }) => {
        setDonnees({
          totalPaye: data?.totalPaye ?? 0,
          lignes: Array.isArray(data?.lignes) ? data.lignes : [],
        });
      })
      .catch((err) => setError(err.response?.data?.error || "Impossible de charger vos paiements."))
      .finally(() => setLoading(false));
  }, []);

  // CA3 : afficher le reçu (puis l'imprimer avec le bouton « Imprimer »)
  const afficherRecu = async (recuId) => {
    setErreurRecu("");
    try {
      const { data } = await apiClient.get(`/reservations/me/recus/${recuId}`);
      setRecuAffiche(data);
    } catch (err) {
      setErreurRecu(err.response?.data?.error || "Impossible d'afficher ce reçu.");
    }
  };

  // CA4 : télécharger le reçu en PDF (le serveur génère le fichier)
  const telechargerPdf = async (recuId, numero) => {
    setErreurRecu("");
    try {
      const { data } = await apiClient.get(`/reservations/me/recus/${recuId}/pdf`, { responseType: "blob" });
      enregistrerFichier(data, `recu-${numero}.pdf`);
    } catch {
      // En mode « blob », le message d'erreur du serveur n'est pas lisible directement
      setErreurRecu("Impossible de télécharger ce reçu. Réessayez plus tard.");
    }
  };

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <div className="no-print">
          <div className="salles-header">
            <div>
              <h1>Mes paiements</h1>
              <p className="subtitle">Retrouvez vos paiements et téléchargez vos reçus.</p>
            </div>
          </div>

          {error && <p className="error" role="alert">{error}</p>}
          {erreurRecu && <p className="error" role="alert">{erreurRecu}</p>}

          {loading ? (
            <p role="status">Chargement de vos paiements...</p>
          ) : !error && donnees.lignes.length === 0 ? (
            // CA6 : aucun paiement ni réservation
            <p className="empty-state">Vous n&apos;avez encore aucune réservation ni aucun paiement.</p>
          ) : !error && (
            <>
              {/* CA2 : total déjà payé */}
              <p className="success" aria-label="Total payé">
                <strong>Total payé : {afficherMontant(donnees.totalPaye)}</strong>
              </p>

              <div className="table-wrapper">
                <table className="salles-table">
                  <thead>
                    <tr>
                      <th>Date du paiement</th>
                      <th>Salle</th>
                      <th>Réservation</th>
                      <th>Montant</th>
                      <th>Mode de paiement</th>
                      <th>N° de reçu</th>
                      <th>Reçu</th>
                    </tr>
                  </thead>
                  <tbody>
                    {donnees.lignes.map((ligne) => (
                      <tr key={ligne.recuId ? `recu-${ligne.recuId}` : `resa-${ligne.reservationId}`}>
                        <td>{ligne.datePaiement ? afficherDateHeure(ligne.datePaiement) : "-"}</td>
                        <th scope="row">{ligne.salleNom}</th>
                        <td>
                          {afficherDate(ligne.dateReservation)}, {afficherHeure(ligne.heureDebut)} - {afficherHeure(ligne.heureFin)}
                        </td>
                        <td>
                          {ligne.montant == null
                            ? "-"
                            : ligne.payee
                              ? afficherMontant(ligne.montant)
                              : `${afficherMontant(ligne.montant)} (à payer)`}
                        </td>
                        <td>{ligne.modePaiement || "-"}</td>
                        <td>
                          {ligne.numeroRecu ? ligne.numeroRecu : ligne.payee ? (
                            // Payée mais aucun reçu enregistré (ex. données de démonstration)
                            <span className="subtitle">Reçu non disponible</span>
                          ) : (
                            <span className="status-badge status-unpaid">Non payée</span>
                          )}
                        </td>
                        <td>
                          {/* CA6 : boutons seulement s'il existe un reçu (donc un paiement enregistré) */}
                          {ligne.recuId && (
                            <div className="form-actions">
                              <button
                                type="button"
                                className="btn-secondary"
                                aria-label={`Afficher le reçu ${ligne.numeroRecu}`}
                                onClick={() => afficherRecu(ligne.recuId)}
                              >
                                Afficher
                              </button>
                              <button
                                type="button"
                                className="btn-secondary"
                                aria-label={`Télécharger le reçu ${ligne.numeroRecu} en PDF`}
                                onClick={() => telechargerPdf(ligne.recuId, ligne.numeroRecu)}
                              >
                                PDF
                              </button>
                            </div>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          )}
        </div>

        {/* Même présentation que le reçu de l'agent de paiement ; seul le reçu est imprimé (index.css) */}
        {recuAffiche && (
          <section className="receipt-section" aria-label="Reçu de paiement">
            <div className="receipt-actions no-print">
              <h2>Reçu de paiement</h2>
              <div className="form-actions">
                <button type="button" onClick={() => window.print()}>Imprimer</button>
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={() => telechargerPdf(recuAffiche.id, recuAffiche.numero)}
                >
                  Télécharger le PDF
                </button>
                <button type="button" className="btn-secondary" onClick={() => setRecuAffiche(null)}>Fermer</button>
              </div>
            </div>
            <article className="receipt-paper">
              <header><h1>CalmaSpace</h1><h2>Reçu de paiement</h2></header>
              <p><strong>Numéro :</strong> {recuAffiche.numero}</p>
              <p><strong>Date d’émission :</strong> {afficherDateHeure(recuAffiche.dateEmission)}</p>
              <hr />
              <p><strong>Client :</strong> {recuAffiche.clientNom}</p>
              <p><strong>Email :</strong> {recuAffiche.clientEmail}</p>
              <p><strong>Salle :</strong> {recuAffiche.salleNom}</p>
              <p>
                <strong>Créneau :</strong> {afficherDate(recuAffiche.dateReservation)},{" "}
                {afficherHeure(recuAffiche.heureDebut)}–{afficherHeure(recuAffiche.heureFin)}
              </p>
              <p><strong>Montant payé :</strong> {afficherMontant(recuAffiche.montant)}</p>
              <p><strong>Mode de paiement :</strong> {recuAffiche.modePaiement}</p>
              <footer>Merci pour votre paiement.</footer>
            </article>
          </section>
        )}
      </main>
    </>
  );
}
