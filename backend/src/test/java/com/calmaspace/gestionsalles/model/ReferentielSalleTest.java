package com.calmaspace.gestionsalles.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US3.1 / GDS-69 : types de salles et équipements définis à un seul endroit (les enums).
 */
class ReferentielSalleTest {

    @Test
    void typesSalle_ontChacunUnLibelleFrancais() {
        assertThat(TypeSalle.BOX_INDIVIDUEL.getLibelle()).isEqualTo("Box individuel");
        assertThat(TypeSalle.SALLE_DE_GROUPE.getLibelle()).isEqualTo("Salle de groupe");
        assertThat(TypeSalle.SALLE_DE_REUNION.getLibelle()).isEqualTo("Salle de réunion");
        assertThat(TypeSalle.SALLE_DE_FORMATION.getLibelle()).isEqualTo("Salle de formation");
    }

    @Test
    void typeSalle_depuisCode_reconnaitUnCodeExistantEtRefuseUnCodeInconnu() {
        assertThat(TypeSalle.depuisCode("SALLE_DE_REUNION")).contains(TypeSalle.SALLE_DE_REUNION);
        assertThat(TypeSalle.depuisCode("CUISINE")).isEmpty();
        assertThat(TypeSalle.depuisCode(null)).isEmpty();
    }

    @Test
    void equipements_listeFermeeContenantLesEquipementsDuCentre() {
        assertThat(Arrays.stream(Equipement.values()).map(Equipement::getLibelle))
                .containsExactlyInAnyOrder(
                        "Écran", "Écran TV", "Prise USB-C", "Casque audio", "Tableau blanc",
                        "Vidéoprojecteur", "Visioconférence", "Micro", "Wi-Fi fibre");
    }

    @Test
    void equipement_depuisLibelle_ignoreCasseEtEspacesEtRefuseUnLibelleInconnu() {
        assertThat(Equipement.depuisLibelle("Tableau blanc")).contains(Equipement.TABLEAU_BLANC);
        assertThat(Equipement.depuisLibelle("  tableau BLANC ")).contains(Equipement.TABLEAU_BLANC);
        assertThat(Equipement.depuisLibelle("Machine à café")).isEmpty();
        assertThat(Equipement.depuisLibelle(null)).isEmpty();
    }
}
