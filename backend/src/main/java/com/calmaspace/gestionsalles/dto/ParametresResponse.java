package com.calmaspace.gestionsalles.dto;

import com.calmaspace.gestionsalles.model.Parametres;

import java.time.LocalTime;

public record ParametresResponse(
        LocalTime heureOuverture,
        LocalTime heureFermeture,
        int dureeMaxMinutes,
        int battementMinutes
) {

    public static ParametresResponse from(Parametres parametres) {
        return new ParametresResponse(
                parametres.getHeureOuverture(),
                parametres.getHeureFermeture(),
                parametres.getDureeMaxMinutes(),
                parametres.getBattementMinutes()
        );
    }
}
