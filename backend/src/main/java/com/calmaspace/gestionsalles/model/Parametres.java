package com.calmaspace.gestionsalles.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalTime;

/**
 * Table à une seule ligne (id fixe = 1) contenant les règles d'exploitation configurées par le
 * gérant : horaires d'ouverture, durée maximale d'une réservation et temps de battement (US5.1).
 */
@Entity
@Table(name = "parametres")
public class Parametres {

    public static final Long ID_UNIQUE = 1L;

    @Id
    private Long id = ID_UNIQUE;

    @Column(name = "heure_ouverture", nullable = false)
    private LocalTime heureOuverture;

    @Column(name = "heure_fermeture", nullable = false)
    private LocalTime heureFermeture;

    @Column(name = "duree_max_minutes", nullable = false)
    private int dureeMaxMinutes;

    @Column(name = "battement_minutes", nullable = false)
    private int battementMinutes;

    protected Parametres() {
    }

    public Parametres(LocalTime heureOuverture, LocalTime heureFermeture, int dureeMaxMinutes, int battementMinutes) {
        this.id = ID_UNIQUE;
        this.heureOuverture = heureOuverture;
        this.heureFermeture = heureFermeture;
        this.dureeMaxMinutes = dureeMaxMinutes;
        this.battementMinutes = battementMinutes;
    }

    public Long getId() {
        return id;
    }

    public LocalTime getHeureOuverture() {
        return heureOuverture;
    }

    public void setHeureOuverture(LocalTime heureOuverture) {
        this.heureOuverture = heureOuverture;
    }

    public LocalTime getHeureFermeture() {
        return heureFermeture;
    }

    public void setHeureFermeture(LocalTime heureFermeture) {
        this.heureFermeture = heureFermeture;
    }

    public int getDureeMaxMinutes() {
        return dureeMaxMinutes;
    }

    public void setDureeMaxMinutes(int dureeMaxMinutes) {
        this.dureeMaxMinutes = dureeMaxMinutes;
    }

    public int getBattementMinutes() {
        return battementMinutes;
    }

    public void setBattementMinutes(int battementMinutes) {
        this.battementMinutes = battementMinutes;
    }
}
