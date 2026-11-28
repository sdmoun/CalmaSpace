import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function SuiviPage() {
  const [reservations, setReservations] = useState([]);

  useEffect(() => {
    apiClient.get("/suivi/reservations").then(({ data }) => setReservations(data));
  }, []);

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Suivi des reservations</h1>
        {reservations.length === 0 ? (
          <p>Aucune reservation pour le moment.</p>
        ) : (
          <ul>
            {reservations.map((r) => (
              <li key={r}>{r}</li>
            ))}
          </ul>
        )}
      </div>
    </>
  );
}
