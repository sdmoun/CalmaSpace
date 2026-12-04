package com.calmaspace.gestionsalles.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "recu_paiement")
public class RecuPaiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false, length = 40)
    private String numero;

    @Column(name = "date_emission", nullable = false, updatable = false)
    private LocalDateTime dateEmission;

    @OneToOne(optional = false)
    @JoinColumn(name = "reservation_id", nullable = false, unique = true, updatable = false)
    private Reservation reservation;

    @Column(name = "client_nom", nullable = false, updatable = false)
    private String clientNom;

    @Column(name = "client_email", nullable = false, updatable = false)
    private String clientEmail;

    @Column(name = "salle_nom", nullable = false, updatable = false)
    private String salleNom;

    @Column(name = "date_reservation", nullable = false, updatable = false)
    private LocalDate dateReservation;

    @Column(name = "heure_debut", nullable = false, updatable = false)
    private LocalTime heureDebut;

    @Column(name = "heure_fin", nullable = false, updatable = false)
    private LocalTime heureFin;

    @Column(nullable = false, precision = 10, scale = 3, updatable = false)
    private BigDecimal montant;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_paiement", nullable = false, updatable = false, length = 20)
    private ModePaiement modePaiement;

    protected RecuPaiement() {
    }

    public RecuPaiement(String numero, LocalDateTime dateEmission, Reservation reservation,
                        BigDecimal montant, ModePaiement modePaiement) {
        this.numero = numero;
        this.dateEmission = dateEmission;
        this.reservation = reservation;
        this.clientNom = reservation.getClient().getPrenom() + " " + reservation.getClient().getNom();
        this.clientEmail = reservation.getClient().getEmail();
        this.salleNom = reservation.getSalle().getNom();
        this.dateReservation = reservation.getDate();
        this.heureDebut = reservation.getHeureDebut();
        this.heureFin = reservation.getHeureFin();
        this.montant = montant;
        this.modePaiement = modePaiement;
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public LocalDateTime getDateEmission() { return dateEmission; }
    public Reservation getReservation() { return reservation; }
    public String getClientNom() { return clientNom; }
    public String getClientEmail() { return clientEmail; }
    public String getSalleNom() { return salleNom; }
    public LocalDate getDateReservation() { return dateReservation; }
    public LocalTime getHeureDebut() { return heureDebut; }
    public LocalTime getHeureFin() { return heureFin; }
    public BigDecimal getMontant() { return montant; }
    public ModePaiement getModePaiement() { return modePaiement; }
}
