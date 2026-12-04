package com.calmaspace.gestionsalles.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

/**
 * Requête de mise à jour des paramètres d'exploitation (US5.1). La cohérence entre heure
 * d'ouverture et heure de fermeture (CA2) est vérifiée par le service, car elle dépend de deux
 * champs à la fois.
 */
public record ParametresRequest(
        @NotNull(message = "L'heure d'ouverture est obligatoire.")
        LocalTime heureOuverture,

        @NotNull(message = "L'heure de fermeture est obligatoire.")
        LocalTime heureFermeture,

        @NotNull(message = "La durée maximale est obligatoire.")
        @Min(value = 0, message = "La durée maximale doit être positive ou nulle.")
        Integer dureeMaxMinutes,

        @NotNull(message = "Le temps de battement est obligatoire.")
        @Min(value = 0, message = "Le temps de battement doit être positif ou nul.")
        Integer battementMinutes
) {
}
