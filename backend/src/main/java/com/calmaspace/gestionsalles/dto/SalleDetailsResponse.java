package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Salle;

import java.util.List;

/** Informations publiques détaillées d'une salle active, avec son tarif par type. */
public record SalleDetailsResponse(
        Long id,
        String nom,
        String type,
        int capacite,
        List<String> equipements,
        TarifResponse tarif
) {

    public static SalleDetailsResponse from(Salle salle, TarifResponse tarif) {
        SalleResponse caracteristiques = SalleResponse.from(salle);
        return new SalleDetailsResponse(
                caracteristiques.id(),
                caracteristiques.nom(),
                caracteristiques.type(),
                caracteristiques.capacite(),
                caracteristiques.equipements(),
                tarif
        );
    }
}
