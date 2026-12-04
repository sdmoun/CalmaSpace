package com.calmaspace.gestionsalles.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Entité JPA représentant une salle du centre CalmaSpace.
 */
@Entity
@Table(name = "salle")
public class Salle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String nom;

    /*
     * US3.1 (CA3) : version "normalisée" du nom (espaces superflus retirés, minuscules).
     * L'index UNIQUE sur cette colonne garantit EN BASE que "Salle A", "salle a" et " Salle A "
     * ne peuvent pas coexister, quelle que soit la collation du SGBD (MySQL, H2...).
     * Elle est calculée automatiquement par majNomNormalise() avant chaque insertion/mise à jour.
     * nullable = true uniquement pour que Hibernate puisse ajouter la colonne sur une base MySQL
     * existante ; NomSalleNormaliseInitializer remplit ensuite les anciennes lignes au démarrage.
     */
    @Column(name = "nom_normalise", unique = true)
    private String nomNormalise;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeSalle type;

    @Column(nullable = false)
    private int capacite;

    // Collection d'équipements chargée immédiatement pour afficher les caractéristiques de la salle
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "salle_equipement", joinColumns = @JoinColumn(name = "salle_id"))
    @Column(name = "equipement")
    private Set<String> equipements = new HashSet<>();

    // true = salle active, false = salle désactivée
    @Column(nullable = false)
    private boolean active = true;

    /**
     * Constructeur sans argument requis par JPA.
     */
    protected Salle() {
    }

    /**
     * Crée une nouvelle salle active avec ses caractéristiques principales.
     */
    public Salle(String nom, TypeSalle type, int capacite, Set<String> equipements) {
        this.nom = nom;
        this.type = type;
        this.capacite = capacite;
        this.equipements = equipements != null ? new HashSet<>(equipements) : new HashSet<>();
        this.active = true;
    }

    /**
     * Normalise un nom de salle pour la comparaison d'unicité :
     * espaces au début/fin retirés, espaces internes multiples réduits à un seul, minuscules.
     * Exemple : "  Salle   A " devient "salle a".
     */
    public static String normaliserNom(String nom) {
        if (nom == null) {
            return null;
        }
        return nom.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /**
     * Recalcule nomNormalise à partir du nom. Appelée automatiquement par JPA
     * juste avant un INSERT (@PrePersist) ou un UPDATE (@PreUpdate).
     */
    @PrePersist
    @PreUpdate
    public void majNomNormalise() {
        this.nomNormalise = normaliserNom(this.nom);
    }

    public String getNomNormalise() {
        return nomNormalise;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public TypeSalle getType() {
        return type;
    }

    public void setType(TypeSalle type) {
        this.type = type;
    }

    public int getCapacite() {
        return capacite;
    }

    public void setCapacite(int capacite) {
        this.capacite = capacite;
    }

    public Set<String> getEquipements() {
        return equipements;
    }

    public void setEquipements(Set<String> equipements) {
        this.equipements = equipements != null ? new HashSet<>(equipements) : new HashSet<>();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
