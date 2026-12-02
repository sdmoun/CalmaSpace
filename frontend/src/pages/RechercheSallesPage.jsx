import { useCallback, useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import { useAuth } from "../context/AuthContext";

const TYPES_SALLE = [
  { value: "", label: "Tous les types" },
  { value: "BOX_INDIVIDUEL", label: "Box individuel" },
  { value: "SALLE_DE_GROUPE", label: "Salle de groupe" },
  { value: "SALLE_DE_REUNION", label: "Salle de réunion" },
  { value: "SALLE_DE_FORMATION", label: "Salle de formation" },
];

function getTodayIso() {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function getTypeLabel(typeValue) {
  return TYPES_SALLE.find((item) => item.value === typeValue)?.label || typeValue;
}

export default function RechercheSallesPage() {
  const { auth } = useAuth();
  const [searchForm, setSearchForm] = useState({
    date: getTodayIso(),
    heureDebut: "09:00",
    heureFin: "11:00",
    personnes: "1",
  });

  const [selectedType, setSelectedType] = useState("");
  const [selectedEquipements, setSelectedEquipements] = useState([]);
  const [availableEquipements, setAvailableEquipements] = useState([]);

  const [salles, setSalles] = useState([]);
  const [loading, setLoading] = useState(true);
  const [validationError, setValidationError] = useState("");
  const [serverError, setServerError] = useState("");

  // Permet d'ignorer les réponses obsolètes si le client enchaîne rapidement les filtres
  const requestIdRef = useRef(0);

  const validateCriteria = (criteria) => {
    if (!criteria.date) {
      return "La date est obligatoire.";
    }
    if (!criteria.heureDebut || !criteria.heureFin) {
      return "Le créneau horaire (début et fin) est obligatoire.";
    }
    if (criteria.heureDebut >= criteria.heureFin) {
      return "L'heure de début doit être antérieure à l'heure de fin.";
    }
    const nbPersonnes = Number(criteria.personnes);
    if (!criteria.personnes || Number.isNaN(nbPersonnes) || !Number.isInteger(nbPersonnes) || nbPersonnes < 1) {
      return "Le nombre de personnes doit être supérieur ou égal à 1.";
    }
    return "";
  };

  const fetchSallesDisponibles = useCallback(async (criteria, typeFilter, equipementsFilter) => {
    const errorMsg = validateCriteria(criteria);
    if (errorMsg) {
      setValidationError(errorMsg);
      setSalles([]);
      setLoading(false);
      return;
    }

    setValidationError("");
    setServerError("");
    setLoading(true);

    const currentRequestId = ++requestIdRef.current;

    const params = new URLSearchParams();
    params.append("date", criteria.date);
    params.append("heureDebut", criteria.heureDebut);
    params.append("heureFin", criteria.heureFin);
    params.append("personnes", String(Number(criteria.personnes)));

    if (typeFilter) {
      params.append("type", typeFilter);
    }
    for (const eq of equipementsFilter) {
      params.append("equipements", eq);
    }

    try {
      const { data } = await apiClient.get("/salles/disponibles", { params });
      if (currentRequestId === requestIdRef.current) {
        setSalles(data);
      }
    } catch (err) {
      if (currentRequestId === requestIdRef.current) {
        setServerError(
          err.response?.data?.error ||
            err.response?.data?.message ||
            "Impossible de rechercher les salles disponibles."
        );
      }
    } finally {
      if (currentRequestId === requestIdRef.current) {
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    let cancelled = false;

    const initialParams = new URLSearchParams({
      date: searchForm.date,
      heureDebut: searchForm.heureDebut,
      heureFin: searchForm.heureFin,
      personnes: String(Number(searchForm.personnes)),
    });

    Promise.all([
      apiClient.get("/salles/equipements").catch(() => ({ data: [] })),
      apiClient.get("/salles/disponibles", { params: initialParams }),
    ])
      .then(([equipementsRes, sallesRes]) => {
        if (cancelled) {
          return;
        }
        if (Array.isArray(equipementsRes.data)) {
          setAvailableEquipements(equipementsRes.data);
        }
        setSalles(Array.isArray(sallesRes.data) ? sallesRes.data : []);
      })
      .catch((err) => {
        if (!cancelled) {
          setServerError(
            err.response?.data?.error ||
              err.response?.data?.message ||
              "Impossible de rechercher les salles disponibles."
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
    // Chargement initial avec les critères par défaut
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    fetchSallesDisponibles(searchForm, selectedType, selectedEquipements);
  };

  const handleTypeChange = (nextType) => {
    setSelectedType(nextType);
    fetchSallesDisponibles(searchForm, nextType, selectedEquipements);
  };

  const handleEquipementToggle = (equipement) => {
    const nextEquipements = selectedEquipements.includes(equipement)
      ? selectedEquipements.filter((item) => item !== equipement)
      : [...selectedEquipements, equipement];

    setSelectedEquipements(nextEquipements);
    fetchSallesDisponibles(searchForm, selectedType, nextEquipements);
  };

  const handleResetFilters = () => {
    setSelectedType("");
    setSelectedEquipements([]);
    fetchSallesDisponibles(searchForm, "", []);
  };

  const hasActiveFilters = Boolean(selectedType) || selectedEquipements.length > 0;

  return (
    <>
      <Navbar />
      <div className="page page-wide">
        <div className="salles-header">
          <div>
            <h1>Rechercher une salle disponible</h1>
            <p className="subtitle">
              Indiquez votre date, créneau et nombre de personnes, puis affinez par type ou équipement.
            </p>
          </div>
        </div>

        <form onSubmit={handleSearchSubmit} className="search-panel" noValidate>
          <div className="search-grid">
            <label>
              Date
              <input
                type="date"
                value={searchForm.date}
                onChange={(e) => setSearchForm({ ...searchForm, date: e.target.value })}
              />
            </label>

            <label>
              Heure de début
              <input
                type="time"
                value={searchForm.heureDebut}
                onChange={(e) => setSearchForm({ ...searchForm, heureDebut: e.target.value })}
              />
            </label>

            <label>
              Heure de fin
              <input
                type="time"
                value={searchForm.heureFin}
                onChange={(e) => setSearchForm({ ...searchForm, heureFin: e.target.value })}
              />
            </label>

            <label>
              Personnes
              <input
                type="number"
                min="1"
                value={searchForm.personnes}
                onChange={(e) => setSearchForm({ ...searchForm, personnes: e.target.value })}
              />
            </label>

            <div className="search-submit-cell">
              <button type="submit" disabled={loading}>
                {loading ? "Recherche..." : "Rechercher"}
              </button>
            </div>
          </div>

          {validationError && (
            <p className="error" role="alert">
              {validationError}
            </p>
          )}
        </form>

        <section className="filter-panel" aria-label="Filtres de salles">
          <div className="filter-header">
            <h2>Filtres</h2>
            {hasActiveFilters && (
              <button
                type="button"
                className="btn-secondary"
                onClick={handleResetFilters}
              >
                Réinitialiser les filtres
              </button>
            )}
          </div>

          <div className="filter-controls">
            <label className="filter-type-field">
              Type de salle
              <select
                value={selectedType}
                onChange={(e) => handleTypeChange(e.target.value)}
              >
                {TYPES_SALLE.map((typeOption) => (
                  <option key={typeOption.value || "ALL"} value={typeOption.value}>
                    {typeOption.label}
                  </option>
                ))}
              </select>
            </label>

            <div className="filter-equipements-field">
              <span className="filter-label">Équipements</span>
              {availableEquipements.length === 0 ? (
                <span className="subtitle">Aucun équipement enregistré</span>
              ) : (
                <div className="equipement-options">
                  {availableEquipements.map((equipement) => {
                    const checked = selectedEquipements.includes(equipement);
                    return (
                      <label
                        key={equipement}
                        className={checked ? "equipement-pill equipement-pill-active" : "equipement-pill"}
                      >
                        <input
                          type="checkbox"
                          checked={checked}
                          onChange={() => handleEquipementToggle(equipement)}
                        />
                        <span>{equipement}</span>
                      </label>
                    );
                  })}
                </div>
              )}
            </div>
          </div>

          {hasActiveFilters && (
            <div className="active-filters" aria-label="Filtres actifs">
              {selectedType && (
                <button
                  type="button"
                  className="filter-chip"
                  onClick={() => handleTypeChange("")}
                  title="Retirer ce filtre"
                >
                  Type : {getTypeLabel(selectedType)} ×
                </button>
              )}
              {selectedEquipements.map((eq) => (
                <button
                  key={eq}
                  type="button"
                  className="filter-chip"
                  onClick={() => handleEquipementToggle(eq)}
                  title="Retirer cet équipement"
                >
                  Équipement : {eq} ×
                </button>
              ))}
            </div>
          )}
        </section>

        {serverError && (
          <p className="error" role="alert">
            {serverError}
          </p>
        )}

        {loading && <p>Recherche des salles libres...</p>}

        {!loading && !serverError && !validationError && (
          <>
            <p className="results-summary">
              {salles.length} {salles.length > 1 ? "salles disponibles" : "salle disponible"}
            </p>

            {salles.length === 0 ? (
              <div className="empty-state" role="status">
                <p>
                  {hasActiveFilters
                    ? "Aucune salle libre ne correspond à vos critères de recherche et aux filtres sélectionnés."
                    : "Aucune salle libre ne correspond à vos critères de recherche."}
                </p>
                {hasActiveFilters && (
                  <button
                    type="button"
                    className="btn-secondary"
                    onClick={handleResetFilters}
                  >
                    Réinitialiser les filtres
                  </button>
                )}
              </div>
            ) : (
              <div className="table-wrapper">
                <table className="salles-table">
                  <thead>
                    <tr>
                      <th>Nom</th>
                      <th>Type</th>
                      <th>Capacité</th>
                      <th>Équipements</th>
                      {auth.role === "CLIENT" && <th>Actions</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {salles.map((salle) => (
                      <tr key={salle.id}>
                        <td>{salle.nom}</td>
                        <td>{salle.type}</td>
                        <td>
                          {salle.capacite} {salle.capacite > 1 ? "personnes" : "personne"}
                        </td>
                        <td>
                          {salle.equipements && salle.equipements.length > 0 ? (
                            <div className="equipement-badges">
                              {salle.equipements.map((eq) => (
                                <span key={eq} className="equipement-badge">
                                  {eq}
                                </span>
                              ))}
                            </div>
                          ) : (
                            "Aucun"
                          )}
                        </td>
                        {auth.role === "CLIENT" && (
                          <td>
                            <Link
                              className="room-details-link"
                              to={`/salles/${salle.id}/details`}
                              aria-label={`Voir les détails de ${salle.nom}`}
                            >
                              Voir les détails
                            </Link>
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </>
        )}
      </div>
    </>
  );
}
