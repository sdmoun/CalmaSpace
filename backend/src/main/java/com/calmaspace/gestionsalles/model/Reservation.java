package com.calmaspace.gestionsalles.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Entité JPA représentant une réservation d'une salle sur un créneau horaire.
 */
@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "salle_id", nullable = false)
    private Salle salle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @Column(nullable = false)
    private LocalDate date;

    @Column(name = "heure_debut", nullable = false)
    private LocalTime heureDebut;

    @Column(name = "heure_fin", nullable = false)
    private LocalTime heureFin;

    @Column(name = "nombre_personnes", nullable = false)
    private int nombrePersonnes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutReservation statut = StatutReservation.CONFIRMEE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NatureReservation nature = NatureReservation.REVISION_PERSONNELLE;

    @Column(nullable = false)
    private boolean payee = false;

    // US6.1 CA4 : tarifs en vigueur copiés à la création/modification de la réservation, pour
    // qu'une modification ultérieure des tarifs (TarifSalle) ne change jamais son prix.
    @Column(name = "tarif_horaire_applique", precision = 10, scale = 3)
    private BigDecimal tarifHoraireApplique;

    @Column(name = "tarif_journalier_applique", precision = 10, scale = 3)
    private BigDecimal tarifJournalierApplique;

    @Column(name = "prix_total", precision = 10, scale = 3)
    private BigDecimal prixTotal;

    protected Reservation() {
    }

    public Reservation(
            Salle salle,
            User client,
            LocalDate date,
            LocalTime heureDebut,
            LocalTime heureFin,
            int nombrePersonnes,
            StatutReservation statut
    ) {
        this(salle, client, date, heureDebut, heureFin, nombrePersonnes, statut,
                NatureReservation.REVISION_PERSONNELLE, false);
    }

    public Reservation(
            Salle salle,
            User client,
            LocalDate date,
            LocalTime heureDebut,
            LocalTime heureFin,
            int nombrePersonnes,
            StatutReservation statut,
            NatureReservation nature,
            boolean payee
    ) {
        this.salle = salle;
        this.client = client;
        this.date = date;
        this.heureDebut = heureDebut;
        this.heureFin = heureFin;
        this.nombrePersonnes = nombrePersonnes;
        this.statut = statut != null ? statut : StatutReservation.CONFIRMEE;
        this.nature = nature != null ? nature : NatureReservation.REVISION_PERSONNELLE;
        this.payee = payee;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Salle getSalle() {
        return salle;
    }

    public void setSalle(Salle salle) {
        this.salle = salle;
    }

    public User getClient() {
        return client;
    }

    public void setClient(User client) {
        this.client = client;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public LocalTime getHeureDebut() {
        return heureDebut;
    }

    public void setHeureDebut(LocalTime heureDebut) {
        this.heureDebut = heureDebut;
    }

    public LocalTime getHeureFin() {
        return heureFin;
    }

    public void setHeureFin(LocalTime heureFin) {
        this.heureFin = heureFin;
    }

    public int getNombrePersonnes() {
        return nombrePersonnes;
    }

    public void setNombrePersonnes(int nombrePersonnes) {
        this.nombrePersonnes = nombrePersonnes;
    }

    public StatutReservation getStatut() {
        return statut;
    }

    public void setStatut(StatutReservation statut) {
        this.statut = statut;
    }

    public NatureReservation getNature() {
        return nature;
    }

    public void setNature(NatureReservation nature) {
        this.nature = nature;
    }

    public boolean isPayee() {
        return payee;
    }

    public void setPayee(boolean payee) {
        this.payee = payee;
    }

    public BigDecimal getTarifHoraireApplique() {
        return tarifHoraireApplique;
    }

    public void setTarifHoraireApplique(BigDecimal tarifHoraireApplique) {
        this.tarifHoraireApplique = tarifHoraireApplique;
    }

    public BigDecimal getTarifJournalierApplique() {
        return tarifJournalierApplique;
    }

    public void setTarifJournalierApplique(BigDecimal tarifJournalierApplique) {
        this.tarifJournalierApplique = tarifJournalierApplique;
    }

    public BigDecimal getPrixTotal() {
        return prixTotal;
    }

    public void setPrixTotal(BigDecimal prixTotal) {
        this.prixTotal = prixTotal;
    }
}
