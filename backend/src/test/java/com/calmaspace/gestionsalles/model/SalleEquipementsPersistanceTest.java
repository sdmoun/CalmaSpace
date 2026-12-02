package com.calmaspace.gestionsalles.model;

import com.calmaspace.gestionsalles.repository.SalleRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US3.1 / GDS-69 : une salle peut avoir zéro, un ou plusieurs équipements.
 */
@DataJpaTest
class SalleEquipementsPersistanceTest {

    @Autowired
    private SalleRepository salleRepository;

    @Autowired
    private EntityManager entityManager;

    /** Enregistre la salle puis la relit depuis la base (cache JPA vidé). */
    private Salle enregistrerEtRelire(Salle salle) {
        Long id = salleRepository.saveAndFlush(salle).getId();
        entityManager.clear();
        return salleRepository.findById(id).orElseThrow();
    }

    @Test
    void salleSansEquipement() {
        Salle relue = enregistrerEtRelire(new Salle("Box Vide", TypeSalle.BOX_INDIVIDUEL, 1, Set.of()));

        assertThat(relue.getEquipements()).isEmpty();
    }

    @Test
    void salleAvecUnEquipement() {
        Salle relue = enregistrerEtRelire(new Salle("Box Un", TypeSalle.BOX_INDIVIDUEL, 1,
                Set.of(Equipement.ECRAN.getLibelle())));

        assertThat(relue.getEquipements()).containsExactly("Écran");
    }

    @Test
    void salleAvecPlusieursEquipements() {
        Salle relue = enregistrerEtRelire(new Salle("Salle Multi", TypeSalle.SALLE_DE_FORMATION, 20,
                Set.of(Equipement.VIDEOPROJECTEUR.getLibelle(), Equipement.MICRO.getLibelle(),
                        Equipement.TABLEAU_BLANC.getLibelle())));

        assertThat(relue.getEquipements())
                .containsExactlyInAnyOrder("Vidéoprojecteur", "Micro", "Tableau blanc");
    }
}
