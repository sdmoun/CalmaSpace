package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.exception.SalleIntrouvableException;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests d'intégration JPA pour {@link SalleService}.
 */
@DataJpaTest
@Import(SalleService.class)
class SalleServiceTest {

    @Autowired
    private SalleService salleService;

    @Autowired
    private SalleRepository salleRepository;

    @Test
    void listerToutes_retourneListeVideQuandAucuneSalleNExiste() {
        List<Salle> salles = salleService.listerToutes();

        assertThat(salles).isEmpty();
    }

    @Test
    void listerToutes_retourneSallesTrieesParNomAvecCaracteristiques() {
        // Insertion dans un ordre non alphabétique avec des statuts actif et désactivé
        Salle salleZenith = new Salle(
                "Salle Zénith",
                TypeSalle.SALLE_DE_FORMATION,
                20,
                Set.of("Vidéoprojecteur", "Tableau blanc")
        );
        salleZenith.setActive(false);

        Salle boxAlpha = new Salle(
                "Box Alpha",
                TypeSalle.BOX_INDIVIDUEL,
                1,
                Set.of("Écran", "Prise USB-C")
        );

        Salle salleMilo = new Salle(
                "Salle Milo",
                TypeSalle.SALLE_DE_REUNION,
                8,
                Set.of("Écran TV", "Visioconférence")
        );

        salleRepository.saveAllAndFlush(List.of(salleZenith, boxAlpha, salleMilo));

        List<Salle> resultat = salleService.listerToutes();

        assertThat(resultat).hasSize(3);
        assertThat(resultat)
                .extracting(Salle::getNom)
                .containsExactly("Box Alpha", "Salle Milo", "Salle Zénith");

        Salle premiere = resultat.get(0);
        assertThat(premiere.getType()).isEqualTo(TypeSalle.BOX_INDIVIDUEL);
        assertThat(premiere.getCapacite()).isEqualTo(1);
        assertThat(premiere.getEquipements()).containsExactlyInAnyOrder("Écran", "Prise USB-C");
        assertThat(premiere.isActive()).isTrue();

        Salle deuxieme = resultat.get(1);
        assertThat(deuxieme.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(deuxieme.getCapacite()).isEqualTo(8);
        assertThat(deuxieme.getEquipements()).containsExactlyInAnyOrder("Écran TV", "Visioconférence");
        assertThat(deuxieme.isActive()).isTrue();

        Salle troisieme = resultat.get(2);
        assertThat(troisieme.getType()).isEqualTo(TypeSalle.SALLE_DE_FORMATION);
        assertThat(troisieme.getCapacite()).isEqualTo(20);
        assertThat(troisieme.getEquipements()).containsExactlyInAnyOrder("Vidéoprojecteur", "Tableau blanc");
        assertThat(troisieme.isActive()).isFalse();
    }

    @Test
    void modifier_metAJourChampsAvecNomNettoye() {
        Salle existante = salleRepository.saveAndFlush(
                new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran"))
        );

        SalleRequest requete = new SalleRequest(
                "  Salle Horizon  ",
                TypeSalle.SALLE_DE_REUNION,
                10,
                List.of("Vidéoprojecteur", "Tableau blanc", "Vidéoprojecteur", " "),
                false
        );

        Salle modifiee = salleService.modifier(existante.getId(), requete);
        salleRepository.flush();

        assertThat(modifiee.getNom()).isEqualTo("Salle Horizon");
        assertThat(modifiee.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(modifiee.getCapacite()).isEqualTo(10);
        assertThat(modifiee.getEquipements()).containsExactlyInAnyOrder("Vidéoprojecteur", "Tableau blanc");
        assertThat(modifiee.isActive()).isFalse();
    }

    @Test
    void modifier_refuseNomIdentiqueAUneAutreSalleSansTenirCompteDeLaCasse() {
        salleRepository.saveAndFlush(new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of()));
        Salle deuxieme = salleRepository.saveAndFlush(
                new Salle("Salle Milo", TypeSalle.SALLE_DE_GROUPE, 4, Set.of())
        );

        SalleRequest requete = new SalleRequest(
                "  box alpha ",
                TypeSalle.SALLE_DE_GROUPE,
                4,
                List.of(),
                true
        );

        assertThatThrownBy(() -> salleService.modifier(deuxieme.getId(), requete))
                .isInstanceOf(NomSalleDejaUtiliseException.class)
                .hasMessage("Une salle porte déjà ce nom");
    }

    @Test
    void modifier_autoriseMemeNomQueLaSalleElleMeme() {
        Salle existante = salleRepository.saveAndFlush(
                new Salle("Box Alpha", TypeSalle.BOX_INDIVIDUEL, 1, Set.of("Écran"))
        );

        SalleRequest requete = new SalleRequest(
                "  box alpha ",
                TypeSalle.BOX_INDIVIDUEL,
                2,
                List.of("Écran", "Casque"),
                true
        );

        Salle modifiee = salleService.modifier(existante.getId(), requete);

        assertThat(modifiee.getNom()).isEqualTo("box alpha");
        assertThat(modifiee.getCapacite()).isEqualTo(2);
        assertThat(modifiee.getEquipements()).containsExactlyInAnyOrder("Écran", "Casque");
    }

    @Test
    void modifier_salleIntrouvable_leveSalleIntrouvableException() {
        SalleRequest requete = new SalleRequest(
                "Salle Inexistante",
                TypeSalle.SALLE_DE_REUNION,
                6,
                List.of(),
                true
        );

        assertThatThrownBy(() -> salleService.modifier(999L, requete))
                .isInstanceOf(SalleIntrouvableException.class)
                .hasMessage("Salle introuvable");
    }
}
