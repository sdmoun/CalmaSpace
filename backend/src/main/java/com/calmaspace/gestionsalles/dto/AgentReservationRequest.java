package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.NatureReservation;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Requête de saisie ou modification d'une réservation par un agent de suivi (US5.5 CA3).
 */
public record AgentReservationRequest(
        @NotBlank(message = "L'email du client est obligatoire.")
        @Email(message = "L'email du client est invalide.")
        String clientEmail,

        @NotNull(message = "La salle est obligatoire.")
        Long salleId,

        @NotNull(message = "La date est obligatoire.")
        LocalDate date,

        @NotNull(message = "L'heure de début est obligatoire.")
        LocalTime heureDebut,

        @NotNull(message = "L'heure de fin est obligatoire.")
        LocalTime heureFin,

        @Min(value = 1, message = "Le nombre de participants doit être un entier supérieur ou égal à 1.")
        int nombrePersonnes,

        @NotNull(message = "La nature de la réservation est obligatoire.")
        NatureReservation nature
) {
}
