import { Link } from "react-router-dom";

export default function AccessDeniedPage() {
  return (
    <div className="page centered">
      <h1>Acces refuse</h1>
      <p>Vous n'avez pas les droits necessaires pour acceder a cette page.</p>
      <Link to="/">Retour a l'accueil</Link>
    </div>
  );
}
