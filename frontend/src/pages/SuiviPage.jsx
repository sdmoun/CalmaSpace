import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";
import ReservationForm from "../components/ReservationForm";

export default function SuiviPage() {
  const [reservations, setReservations] = useState([]);

  useEffect(() => {
    apiClient.get("/suivi/reservations").then(({ data }) => setReservations(data));
  }, []);

  return (
    <>
      <Navbar />
      <main className="page page-wide">
        <h1>Suivi des reservations</h1>
        <ReservationForm isAgentMode />
        <section style={{ marginTop: "1.5rem" }}>
          <h2>Réservations du jour</h2>
          {reservations.length === 0 ? (
            <p className="empty-state">Aucune reservation pour le moment.</p>
          ) : (
            <ul>
              {reservations.map((r) => (
                <li key={r}>{r}</li>
              ))}
            </ul>
          )}
        </section>
      </main>
    </>
  );
}
