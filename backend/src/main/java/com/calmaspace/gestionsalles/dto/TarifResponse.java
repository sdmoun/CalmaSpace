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
                tarif.getTypeSalle().getLibelle(),
                tarif.getTarifHoraire(),
                tarif.getTarifJournalier(),
                "TND"
        );
    }
}
