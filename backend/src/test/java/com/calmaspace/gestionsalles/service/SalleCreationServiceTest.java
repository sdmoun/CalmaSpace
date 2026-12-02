package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US3.1 / GDS-73 : enregistrement d'une salle (CA3 unicité, CA4 visibilité) avec une vraie base H2.
 */
@DataJpaTest
@Import(SalleService.class)
class SalleCreationServiceTest {

    @Autowired
    private SalleService salleService;

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private EntityManager entityManager;

    private static SalleValidator.SalleValidee salle(String nom) {
        return new SalleValidator.SalleValidee(nom, TypeSalle.SALLE_DE_REUNION, 8,
                new LinkedHashSet<>(List.of("Tableau blanc", "Vidéoprojecteur")));
    }

    // ---------- CA4 : enregistrement complet ----------

    @Test
    void creer_enregistreToutesLesDonneesEquipementsCompris() {
        Long id = salleService.creer(salle("Salle Nova")).getId();
        entityManager.flush();
        entityManager.clear(); // force la relecture depuis la base

        Salle relue = salleRepository.findById(id).orElseThrow();
        assertThat(relue.getNom()).isEqualTo("Salle Nova");
        assertThat(relue.getNomNormalise()).isEqualTo("salle nova");
        assertThat(relue.getType()).isEqualTo(TypeSalle.SALLE_DE_REUNION);
        assertThat(relue.getCapacite()).isEqualTo(8);
        assertThat(relue.getEquipements()).containsExactlyInAnyOrder("Tableau blanc", "Vidéoprojecteur");
        assertThat(relue.isActive()).isTrue();
    }

    @Test
    void creer_salleSansEquipement() {
        Salle creee = salleService.creer(new SalleValidator.SalleValidee(
                "Box Solo", TypeSalle.BOX_INDIVIDUEL, 1, Set.of()));

        assertThat(creee.getEquipements()).isEmpty();
    }

    @Test
    void creer_salleApparaitDansLaListeDesSalles() {
        salleService.creer(salle("Salle Nova"));

        assertThat(salleService.listerToutes()).extracting(Salle::getNom).contains("Salle Nova");
    }

    @Test
    void creer_salleEstProposeeALaReservation() {
        salleService.creer(salle("Salle Nova"));

        List<Salle> disponibles = salleService.rechercherDisponibles(
                LocalDate.now().plusDays(1), LocalTime.of(9, 0), LocalTime.of(11, 0), 8, null, null);

        assertThat(disponibles).extracting(Salle::getNom).contains("Salle Nova");
    }

    // ---------- CA3 : unicité du nom ----------

    @Test
    void creer_memeNomExact_deuxiemeRefuseeEtNombreDeSallesInchange() {
        salleService.creer(salle("Salle A"));
        long avant = salleRepository.count();

        assertThatThrownBy(() -> salleService.creer(salle("Salle A")))
                .isInstanceOf(NomSalleDejaUtiliseException.class)
                .hasMessage("Une salle porte déjà ce nom : Salle A");
        assertThat(salleRepository.count()).isEqualTo(avant);
    }

    /** Règle décidée à l'étape 0 : ni la casse ni les espaces ne distinguent deux noms. */
    @ParameterizedTest
    @ValueSource(strings = {"salle a", "SALLE A", " Salle A ", "Salle   A", "  sAlLe    a  "})
    void creer_nomEquivalentACasseOuEspacesPres_refuseEtNombreInchange(String nomEquivalent) {
        salleService.creer(salle("Salle A"));
        long avant = salleRepository.count();

        assertThatThrownBy(() -> salleService.creer(salle(nomEquivalent)))
                .isInstanceOf(NomSalleDejaUtiliseException.class);
        assertThat(salleRepository.count()).isEqualTo(avant);
    }

    @Test
    void creer_nomDifferent_accepte() {
        salleService.creer(salle("Salle A"));

        salleService.creer(salle("Salle AB"));

        assertThat(salleRepository.count()).isEqualTo(2);
    }

    @Test
    void creer_nomDejaPrisParUneSalleDesactivee_refuse() {
        Salle desactivee = new Salle("Salle Archive", TypeSalle.SALLE_DE_GROUPE, 4, Set.of());
        desactivee.setActive(false);
        salleRepository.saveAndFlush(desactivee);

        assertThatThrownBy(() -> salleService.creer(salle("salle archive")))
                .isInstanceOf(NomSalleDejaUtiliseException.class);
    }

    // ---------- Cohérence avec la modification (évite une erreur 500 due à la contrainte) ----------

    @Test
    void modifier_versNomEquivalentDUneAutreSalleAvecEspaces_leveNomDejaUtilise() {
        salleService.creer(salle("Salle A"));
        Salle autre = salleService.creer(salle("Salle B"));

        SalleRequest requete = new SalleRequest("salle   a", TypeSalle.SALLE_DE_REUNION, 8, List.of(), true);

        assertThatThrownBy(() -> salleService.modifier(autre.getId(), requete))
                .isInstanceOf(NomSalleDejaUtiliseException.class);
    }
}
