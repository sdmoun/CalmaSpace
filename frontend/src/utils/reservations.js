// Règle partagée par « Mes réservations » (client, US5.9 CA5) et le planning de l'agent (US5.10) :
// une réservation est modifiable seulement si elle n'est pas annulée, pas payée et pas encore
// commencée. Annuler suit exactement la même règle (le bouton « Annuler » réutilise cette fonction).
// (Simple confort d'affichage : le serveur refuse de toute façon les autres cas.)
export function estModifiable(reservation, maintenant = new Date()) {
  if (reservation.statut === "ANNULEE") return false;
  if (reservation.payee) return false;
  const heure = (reservation.heureDebut || "").slice(0, 5);
  const debut = new Date(`${reservation.date}T${heure}`);
  return debut > maintenant;
}
