package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Equipement;
import com.calmaspace.gestionsalles.model.TypeSalle;

import java.util.Arrays;
import java.util.List;

/**
 * Référentiel envoyé au formulaire « Ajouter une salle » : types possibles et équipements possibles.
 * Construit directement depuis les enums pour que le frontend n'ait pas à recopier ces listes.
 */
public record ReferentielSalleResponse(List<TypeOption> types, List<String> equipements) {

    /** Un type de salle : son code (envoyé à l'API) et son libellé (affiché). */
    public record TypeOption(String code, String libelle) {
    }

    public static ReferentielSalleResponse depuisEnums() {
        List<TypeOption> types = Arrays.stream(TypeSalle.values())
                .map(type -> new TypeOption(type.name(), type.getLibelle()))
                .toList();
        List<String> equipements = Arrays.stream(Equipement.values())
                .map(Equipement::getLibelle)
                .toList();
        return new ReferentielSalleResponse(types, equipements);
    }
}
