package com.calmaspace.gestionsalles.dto;

import java.util.List;

/**
 * US3.1 : corps de la requête POST /api/salles (ajout d'une salle par le gérant).
 *
 * Pourquoi des types "souples" (String / Object) au lieu de TypeSalle / int ?
 * - avec un int, Jackson transformerait silencieusement 2.5 en 2 ;
 * - avec TypeSalle ou int, une valeur inconnue ("CUISINE", "abc") ferait échouer la lecture du JSON
 *   AVANT notre validation, sans message précis sur le champ.
 * On reçoit donc les valeurs brutes et c'est {@code SalleValidator} qui décide, champ par champ.
 */
public record CreerSalleRequest(
        String nom,
        String type,
        Object capacite,
        List<String> equipements
) {
}
