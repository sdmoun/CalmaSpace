import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import { useAuth } from "../context/AuthContext";

export default function TarifsPage() {
  const { auth } = useAuth();
  const canEdit = auth.role === "GERANT";
  const [tarifs, setTarifs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [savingType, setSavingType] = useState("");
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  // { [typeSalle]: { tarifHoraire?: string, tarifJournalier?: string } } : erreurs affichées
  // sous le champ concerné plutôt que dans le bandeau général (US6.1 CA2).
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    apiClient.get("/tarifs")
      .then(({ data }) => setTarifs(Array.isArray(data) ? data : []))
      .catch((err) => setError(err.response?.data?.error || "Impossible de charger les tarifs."))
      .finally(() => setLoading(false));
  }, []);

  const handleRateChange = (typeSalle, field, value) => {
    setTarifs((current) => current.map((tarif) => (
      tarif.typeSalle === typeSalle ? { ...tarif, [field]: value } : tarif
    )));
  };

  const saveTarif = async (tarif) => {
    setSavingType(tarif.typeSalle);
    setError("");
    setMessage("");
    setFieldErrors((current) => ({ ...current, [tarif.typeSalle]: {} }));
    try {
      const { data } = await apiClient.put(`/tarifs/${tarif.typeSalle}`, {
        tarifHoraire: Number(tarif.tarifHoraire),
        tarifJournalier: Number(tarif.tarifJournalier),
      });
      setTarifs((current) => current.map((item) => (
        item.typeSalle === data.typeSalle ? data : item
      )));
      setMessage(`Tarifs enregistrés pour ${data.libelleTypeSalle}.`);
    } catch (err) {
      const errorsDesChamps = err.response?.data?.fields;
      if (errorsDesChamps) {
        setFieldErrors((current) => ({ ...current, [tarif.typeSalle]: errorsDesChamps }));
      } else {
        setError(err.response?.data?.error || "Impossible d’enregistrer ces tarifs.");
      }
    } finally {
      setSavingType("");
    }
  };

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <h1>Tarification</h1>
        <p className="subtitle">
          {canEdit
            ? "Configurez les tarifs en dinars tunisiens (DT). Ils sont appliqués à toutes les salles du même type."
            : "Tarifs en dinars tunisiens (DT), applicables à toutes les salles du même type."}
        </p>
        {canEdit && (
          <p className="info" role="note">
            Les premiers montants sont des valeurs de démonstration. Vous pouvez les modifier selon les tarifs réels du centre.
          </p>
        )}
        {error && <p className="error" role="alert">{error}</p>}
        {message && <p className="info" role="status">{message}</p>}
        {loading ? (
          <p role="status">Chargement des tarifs...</p>
        ) : tarifs.length === 0 ? (
          <p className="empty-state">Aucun tarif configuré.</p>
        ) : (
          <div className="table-wrapper">
            <table className="salles-table">
              <thead>
                <tr>
                  <th>Type de salle</th>
                  <th>Tarif par heure (DT)</th>
                  <th>Tarif par journée (DT)</th>
                  {canEdit && <th>Action</th>}
                </tr>
              </thead>
              <tbody>
                {tarifs.map((tarif) => (
                  <tr key={tarif.typeSalle}>
                    <th scope="row">{tarif.libelleTypeSalle}</th>
                    <td>
                      {canEdit ? (
                        <>
                          <label className="tariff-input-label" htmlFor={`hour-${tarif.typeSalle}`}>
                            Tarif horaire
                          </label>
                          <input
                            id={`hour-${tarif.typeSalle}`}
                            aria-label={`Tarif horaire - ${tarif.libelleTypeSalle}`}
                            type="number"
                            min="0"
                            step="0.001"
                            value={tarif.tarifHoraire}
                            onChange={(event) => handleRateChange(tarif.typeSalle, "tarifHoraire", event.target.value)}
                          />
                          {fieldErrors[tarif.typeSalle]?.tarifHoraire && (
                            <p className="error" role="alert">{fieldErrors[tarif.typeSalle].tarifHoraire}</p>
                          )}
                        </>
                      ) : (
                        tarif.tarifHoraire
                      )}
                    </td>
                    <td>
                      {canEdit ? (
                        <>
                          <label className="tariff-input-label" htmlFor={`day-${tarif.typeSalle}`}>
                            Tarif journalier
                          </label>
                          <input
                            id={`day-${tarif.typeSalle}`}
                            aria-label={`Tarif journalier - ${tarif.libelleTypeSalle}`}
                            type="number"
                            min="0"
                            step="0.001"
                            value={tarif.tarifJournalier}
                            onChange={(event) => handleRateChange(tarif.typeSalle, "tarifJournalier", event.target.value)}
                          />
                          {fieldErrors[tarif.typeSalle]?.tarifJournalier && (
                            <p className="error" role="alert">{fieldErrors[tarif.typeSalle].tarifJournalier}</p>
                          )}
                        </>
                      ) : (
                        tarif.tarifJournalier
                      )}
                    </td>
                    {canEdit && (
                      <td>
                        <button
                          type="button"
                          disabled={Boolean(savingType)}
                          onClick={() => saveTarif(tarif)}
                        >
                          {savingType === tarif.typeSalle ? "Enregistrement..." : "Enregistrer"}
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </main>
    </>
  );
}
