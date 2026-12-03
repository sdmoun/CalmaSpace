package com.calmaspace.gestionsalles.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Tarifs horaires et journaliers configurés par type de salle. */
@Entity
@Table(name = "tarif_salle")
public class TarifSalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_salle", nullable = false, unique = true, length = 40)
    private TypeSalle typeSalle;

    @Column(name = "tarif_horaire", nullable = false, precision = 10, scale = 3)
    private BigDecimal tarifHoraire;

    @Column(name = "tarif_journalier", nullable = false, precision = 10, scale = 3)
    private BigDecimal tarifJournalier;

    protected TarifSalle() {
    }

    public TarifSalle(TypeSalle typeSalle, BigDecimal tarifHoraire, BigDecimal tarifJournalier) {
        this.typeSalle = typeSalle;
        this.tarifHoraire = tarifHoraire;
        this.tarifJournalier = tarifJournalier;
    }

    public Long getId() {
        return id;
    }

    public TypeSalle getTypeSalle() {
        return typeSalle;
    }

    public void setTypeSalle(TypeSalle typeSalle) {
        this.typeSalle = typeSalle;
    }

    public BigDecimal getTarifHoraire() {
        return tarifHoraire;
    }

    public void setTarifHoraire(BigDecimal tarifHoraire) {
        this.tarifHoraire = tarifHoraire;
    }

    public BigDecimal getTarifJournalier() {
        return tarifJournalier;
    }

    public void setTarifJournalier(BigDecimal tarifJournalier) {
        this.tarifJournalier = tarifJournalier;
    }
}
