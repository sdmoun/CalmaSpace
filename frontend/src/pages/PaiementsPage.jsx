import { useState } from "react";
import apiClient from "../api/client";
import Navbar from "../components/Navbar";

export default function PaiementsPage() {
  const [message, setMessage] = useState("");

  const handleEnregistrer = async () => {
    await apiClient.post("/paiements", {});
    setMessage("Paiement enregistre.");
  };

  return (
    <>
      <Navbar />
      <div className="page">
        <h1>Paiements</h1>
        {message && <p className="info">{message}</p>}
        <button onClick={handleEnregistrer}>Enregistrer un paiement de test</button>
      </div>
    </>
  );
}
