package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.TypeSalle;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Objects;

/**
 * DTO de requête pour la création ou la modification d'une salle.
 */
public record SalleRequest(
        @NotBlank(message = "Le nom de la salle est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String nom,

        @NotNull(message = "Le type de salle est obligatoire")
        TypeSalle type,

        @Min(value = 1, message = "La capacité doit être supérieure à 0")
        int capacite,

        List<String> equipements
        // Pas de champ "active" : le statut se change uniquement via PATCH /api/salles/{id}/statut,
        // qui vérifie d'abord les réservations futures. (Un "boolean" absent du JSON ferait
        // d'ailleurs échouer Jackson 3 avec "corps JSON mal formé".)
) {

    /**
     * Normalise la liste des équipements (sans valeurs vides ni doublons).
     */
    public SalleRequest {
        equipements = equipements == null
                ? List.of()
                : equipements.stream()
                        .filter(Objects::nonNull)
                        .map(String::trim)
                        .filter(e -> !e.isEmpty())
                        .distinct()
                        .toList();
    }
}
