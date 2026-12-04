package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * US3.1 / GDS-73 (CA3) : deux gérants ajoutent le même nom au même instant.
 * Les deux passent la vérification existsByNomNormalise ; la base refuse le second INSERT.
 * Le service doit alors renvoyer le même refus "nom déjà utilisé" (409), pas une erreur 500.
 */
class SalleServiceConcurrenceTest {

    @Test
    void creer_violationDeLaContrainteUniqueEnBase_estTraduiteEnNomDejaUtilise() {
        SalleRepository repository = mock(SalleRepository.class);
        when(repository.existsByNomNormalise("salle a")).thenReturn(false);
        when(repository.saveAndFlush(any(Salle.class)))
                .thenThrow(new DataIntegrityViolationException("Unique index violation: nom_normalise"));
        SalleService service = new SalleService(repository);

        assertThatThrownBy(() -> service.creer(
                new SalleValidator.SalleValidee("Salle A", TypeSalle.SALLE_DE_GROUPE, 4, Set.of())))
                .isInstanceOf(NomSalleDejaUtiliseException.class)
                .hasMessage("Une salle porte déjà ce nom : Salle A");
    }
}
