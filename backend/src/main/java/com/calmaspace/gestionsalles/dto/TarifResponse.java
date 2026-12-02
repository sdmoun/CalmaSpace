package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.model.TypeSalle;

import java.math.BigDecimal;

public record TarifResponse(
        TypeSalle typeSalle,
        String libelleTypeSalle,
        BigDecimal tarifHoraire,
        BigDecimal tarifJournalier,
        String devise
) {

    public static TarifResponse from(TarifSalle tarif) {
        return new TarifResponse(
                tarif.getTypeSalle(),
                formatType(tarif.getTypeSalle()),
                tarif.getTarifHoraire(),
                tarif.getTarifJournalier(),
                "TND"
        );
    }

    private static String formatType(TypeSalle type) {
        return switch (type) {
            case BOX_INDIVIDUEL -> "Box individuel";
            case SALLE_DE_GROUPE -> "Salle de groupe";
            case SALLE_DE_REUNION -> "Salle de réunion";
            case SALLE_DE_FORMATION -> "Salle de formation";
        };
    }
}
