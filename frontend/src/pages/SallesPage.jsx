import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function SallesPage() {
  const [salles, setSalles] = useState([]);

  useEffect(() => {
    apiClient.get("/salles").then(({ data }) => setSalles(data));
  }, []);

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Gestion des salles</h1>
        <ul>
          {salles.map((salle) => (
            <li key={salle}>{salle}</li>
          ))}
        </ul>
      </div>
    </>
  );
}
