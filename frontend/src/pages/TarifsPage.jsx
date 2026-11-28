import { useEffect, useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function TarifsPage() {
  const [tarifs, setTarifs] = useState({});

  useEffect(() => {
    apiClient.get("/tarifs").then(({ data }) => setTarifs(data));
  }, []);

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Tarification</h1>
        <ul>
          {Object.entries(tarifs).map(([salle, prix]) => (
            <li key={salle}>{salle} : {prix} EUR</li>
          ))}
        </ul>
      </div>
    </>
  );
}
