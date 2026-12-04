package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreerSalleRequest;
import com.calmaspace.gestionsalles.exception.SalleInvalideException;
import com.calmaspace.gestionsalles.model.Equipement;
import com.calmaspace.gestionsalles.model.TypeSalle;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * US3.1 / GDS-71 (CA2) : règles de validation d'une nouvelle salle.
 *
 * Classe "pure" (aucune dépendance Spring, méthodes statiques) : facile à tester unitairement.
 * Toutes les erreurs sont collectées avant de lever l'exception, pour que le gérant
 * voie tous les champs à corriger en une seule fois.
 */
public final class SalleValidator {

    static final int NOM_LONGUEUR_MAX = 100;

    private SalleValidator() {
    }

    /**
     * Données d'une salle APRÈS validation : nom nettoyé, type converti en enum,
     * capacité en int, équipements sous leur libellé officiel et sans doublon.
     * Le service n'accepte que ce type : il ne peut pas recevoir de données non validées.
     */
    public record SalleValidee(String nom, TypeSalle type, int capacite, Set<String> equipements) {
    }

    /**
     * Valide la requête. Renvoie les données nettoyées, ou lève {@link SalleInvalideException}
     * contenant un message par champ invalide.
     */
    public static SalleValidee valider(CreerSalleRequest request) {
        Map<String, String> erreurs = new LinkedHashMap<>();

        String nom = validerNom(request.nom(), erreurs);
        TypeSalle type = validerType(request.type(), erreurs);
        Integer capacite = validerCapacite(request.capacite(), erreurs);
        Set<String> equipements = validerEquipements(request.equipements(), erreurs);

        if (!erreurs.isEmpty()) {
            throw new SalleInvalideException(erreurs);
        }
        return new SalleValidee(nom, type, capacite, equipements);
    }

    private static String validerNom(String nomBrut, Map<String, String> erreurs) {
        if (nomBrut == null || nomBrut.isBlank()) {
            erreurs.put("nom", "Le nom de la salle est obligatoire");
            return null;
        }
        // Espaces autour retirés et espaces internes multiples réduits à un seul
        String nom = nomBrut.trim().replaceAll("\\s+", " ");
        if (nom.length() > NOM_LONGUEUR_MAX) {
            erreurs.put("nom", "Le nom ne doit pas dépasser " + NOM_LONGUEUR_MAX + " caractères");
            return null;
        }
        return nom;
    }

    private static TypeSalle validerType(String typeBrut, Map<String, String> erreurs) {
        if (typeBrut == null || typeBrut.isBlank()) {
            erreurs.put("type", "Le type de salle est obligatoire");
            return null;
        }
        Optional<TypeSalle> type = TypeSalle.depuisCode(typeBrut);
        if (type.isEmpty()) {
            erreurs.put("type", "Type de salle inconnu : " + typeBrut);
            return null;
        }
        return type.get();
    }

    /**
     * La capacité doit être un nombre ENTIER du JSON (ex : 8), strictement positif.
     * Selon la valeur reçue, Jackson fournit : Integer/Long/BigInteger pour un entier,
     * Double pour 2.5, String pour "abc", Boolean pour true...
     */
    private static Integer validerCapacite(Object capaciteBrute, Map<String, String> erreurs) {
        if (capaciteBrute == null) {
            erreurs.put("capacite", "La capacité est obligatoire");
            return null;
        }

        boolean estEntier = capaciteBrute instanceof Integer
                || capaciteBrute instanceof Long
                || capaciteBrute instanceof Short
                || capaciteBrute instanceof Byte
                || capaciteBrute instanceof BigInteger;
        if (!estEntier) {
            erreurs.put("capacite", "La capacité doit être un nombre entier");
            return null;
        }

        // BigInteger permet de comparer sans risque de dépassement, quelle que soit la taille
        BigInteger valeur = new BigInteger(capaciteBrute.toString());
        if (valeur.signum() <= 0) {
            erreurs.put("capacite", "La capacité doit être un entier strictement positif");
            return null;
        }
        if (valeur.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) {
            erreurs.put("capacite", "La capacité est trop grande");
            return null;
        }
        return valeur.intValue();
    }

    private static Set<String> validerEquipements(List<String> equipementsBruts, Map<String, String> erreurs) {
        // LinkedHashSet : garde l'ordre de saisie et supprime les doublons
        Set<String> equipements = new LinkedHashSet<>();
        if (equipementsBruts == null) {
            return equipements;
        }
        for (String libelle : equipementsBruts) {
            if (libelle == null || libelle.isBlank()) {
                erreurs.put("equipements", "Un équipement ne peut pas être vide");
                return equipements;
            }
            Optional<Equipement> equipement = Equipement.depuisLibelle(libelle);
            if (equipement.isEmpty()) {
                erreurs.put("equipements", "Équipement inconnu : " + libelle.trim());
                return equipements;
            }
            equipements.add(equipement.get().getLibelle());
        }
        return equipements;
    }
}
