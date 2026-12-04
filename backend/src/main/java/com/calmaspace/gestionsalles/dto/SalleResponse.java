package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;

import java.util.Comparator;
import java.util.List;

/**
 * DTO exposant les informations d'une salle sans divulguer l'entité JPA.
 */
public record SalleResponse(
        Long id,
        String nom,
        String type,
        int capacite,
        List<String> equipements,
        boolean active
) {

    /**
     * Convertit une entité {@link Salle} en {@link SalleResponse} avec équipements triés
     * et type sous forme de libellé lisible.
     */
    public static SalleResponse from(Salle salle) {
        List<String> equipementsTries = salle.getEquipements() == null
                ? List.of()
                : salle.getEquipements().stream()
                        .sorted(Comparator.naturalOrder())
                        .toList();

        return new SalleResponse(
                salle.getId(),
                salle.getNom(),
                formatType(salle.getType()),
                salle.getCapacite(),
                equipementsTries,
                salle.isActive()
        );
    }

    private static String formatType(TypeSalle type) {
        // Le libellé est défini une seule fois, dans l'enum TypeSalle
        return type == null ? "" : type.getLibelle();
    }
}
