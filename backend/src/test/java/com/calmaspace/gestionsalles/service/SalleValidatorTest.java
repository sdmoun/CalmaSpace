package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.CreerSalleRequest;
import com.calmaspace.gestionsalles.exception.SalleInvalideException;
import com.calmaspace.gestionsalles.model.TypeSalle;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * US3.1 / GDS-71 (CA2) : tests unitaires des règles de validation d'une nouvelle salle.
 */
class SalleValidatorTest {

    /** Requête valide de référence ; chaque test n'en modifie qu'un champ. */
    private static CreerSalleRequest requete(String nom, String type, Object capacite, List<String> equipements) {
        return new CreerSalleRequest(nom, type, capacite, equipements);
    }

    private static CreerSalleRequest valide() {
        return requete("Salle Nova", "SALLE_DE_REUNION", 8, List.of("Tableau blanc"));
    }

    /** Valide la requête et renvoie les erreurs par champ (échoue si aucune erreur). */
    private static Map<String, String> erreurs(CreerSalleRequest request) {
        SalleInvalideException ex = catchThrowableOfType(SalleInvalideException.class,
                () -> SalleValidator.valider(request));
        assertThat(ex).as("la requête aurait dû être refusée").isNotNull();
        return ex.getErreurs();
    }

    // ---------- Nom ----------

    @Test
    void nomVide_refuse() {
        assertThat(erreurs(requete("", "SALLE_DE_REUNION", 8, List.of())))
                .containsOnly(Map.entry("nom", "Le nom de la salle est obligatoire"));
    }

    @Test
    void nomComposeUniquementDEspaces_refuse() {
        assertThat(erreurs(requete("    ", "SALLE_DE_REUNION", 8, List.of())))
                .containsOnly(Map.entry("nom", "Le nom de la salle est obligatoire"));
    }

    @Test
    void nomAbsent_refuse() {
        assertThat(erreurs(requete(null, "SALLE_DE_REUNION", 8, List.of())))
                .containsOnly(Map.entry("nom", "Le nom de la salle est obligatoire"));
    }

    @Test
    void nomTropLong_refuse() {
        assertThat(erreurs(requete("A".repeat(101), "SALLE_DE_REUNION", 8, List.of())))
                .containsOnly(Map.entry("nom", "Le nom ne doit pas dépasser 100 caractères"));
    }

    @Test
    void nom_estNettoye() {
        SalleValidator.SalleValidee validee = SalleValidator.valider(
                requete("  Salle   Nova  ", "SALLE_DE_REUNION", 8, List.of()));

        assertThat(validee.nom()).isEqualTo("Salle Nova");
    }

    // ---------- Type ----------

    @Test
    void typeAbsent_refuse() {
        assertThat(erreurs(requete("Salle Nova", null, 8, List.of())))
                .containsOnly(Map.entry("type", "Le type de salle est obligatoire"));
    }

    @Test
    void typeVide_refuse() {
        assertThat(erreurs(requete("Salle Nova", "", 8, List.of())))
                .containsOnly(Map.entry("type", "Le type de salle est obligatoire"));
    }

    @Test
    void typeInexistant_refuse() {
        assertThat(erreurs(requete("Salle Nova", "CUISINE", 8, List.of())))
                .containsOnly(Map.entry("type", "Type de salle inconnu : CUISINE"));
    }

    // ---------- Capacité ----------

    @Test
    void capaciteAbsente_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", null, List.of())))
                .containsOnly(Map.entry("capacite", "La capacité est obligatoire"));
    }

    @Test
    void capaciteZero_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", 0, List.of())))
                .containsOnly(Map.entry("capacite", "La capacité doit être un entier strictement positif"));
    }

    @Test
    void capaciteNegative_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", -1, List.of())))
                .containsOnly(Map.entry("capacite", "La capacité doit être un entier strictement positif"));
    }

    @Test
    void capaciteDecimale_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", 2.5, List.of())))
                .containsOnly(Map.entry("capacite", "La capacité doit être un nombre entier"));
    }

    @Test
    void capaciteTexte_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", "abc", List.of())))
                .containsOnly(Map.entry("capacite", "La capacité doit être un nombre entier"));
    }

    @Test
    void capaciteBooleen_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", true, List.of())))
                .containsOnly(Map.entry("capacite", "La capacité doit être un nombre entier"));
    }

    @Test
    void capaciteHorsLimiteDesEntiers_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", 3_000_000_000L, List.of())))
                .containsOnly(Map.entry("capacite", "La capacité est trop grande"));
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION",
                new BigInteger("99999999999999999999"), List.of())))
                .containsOnly(Map.entry("capacite", "La capacité est trop grande"));
    }

    @Test
    void capaciteEgaleA1_acceptee() {
        assertThat(SalleValidator.valider(requete("Box", "BOX_INDIVIDUEL", 1, List.of())).capacite())
                .isEqualTo(1);
    }

    @Test
    void grandeCapaciteValide_acceptee() {
        assertThat(SalleValidator.valider(requete("Amphi", "SALLE_DE_FORMATION", 10_000, List.of())).capacite())
                .isEqualTo(10_000);
        assertThat(SalleValidator.valider(requete("Max", "SALLE_DE_FORMATION", Integer.MAX_VALUE, List.of()))
                .capacite()).isEqualTo(Integer.MAX_VALUE);
    }

    // ---------- Équipements ----------

    @Test
    void equipementInexistant_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", 8, List.of("Tableau blanc", "Laser"))))
                .containsOnly(Map.entry("equipements", "Équipement inconnu : Laser"));
    }

    @Test
    void equipementVideOuNull_refuse() {
        assertThat(erreurs(requete("Salle Nova", "SALLE_DE_REUNION", 8, Arrays.asList("Écran", null))))
                .containsOnly(Map.entry("equipements", "Un équipement ne peut pas être vide"));
    }

    @Test
    void equipementsAbsents_accepteAvecListeVide() {
        assertThat(SalleValidator.valider(requete("Salle Nova", "SALLE_DE_REUNION", 8, null)).equipements())
                .isEmpty();
    }

    @Test
    void equipements_libellesOfficielsEtSansDoublon() {
        SalleValidator.SalleValidee validee = SalleValidator.valider(requete("Salle Nova", "SALLE_DE_REUNION", 8,
                List.of(" tableau BLANC", "Tableau blanc", "Micro")));

        assertThat(validee.equipements()).containsExactly("Tableau blanc", "Micro");
    }

    // ---------- Cas valide et erreurs multiples ----------

    @Test
    void requeteValide_renvoieDesDonneesTypees() {
        SalleValidator.SalleValidee validee = SalleValidator.valider(valide());

        assertThat(validee.nom()).isEqualTo("Salle Nova");
        assertThat(validee.type()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(validee.capacite()).isEqualTo(8);
        assertThat(validee.equipements()).containsExactly("Tableau blanc");
    }

    @Test
    void plusieursChampsInvalides_chaqueChampASonMessage() {
        assertThat(erreurs(requete(" ", "CUISINE", "abc", List.of("Laser"))))
                .containsOnlyKeys("nom", "type", "capacite", "equipements");
    }
}
