package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.TarifUpdateRequest;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(TarifService.class)
class TarifServiceTest {

    @Autowired
    private TarifService tarifService;

    @Autowired
    private TarifSalleRepository tarifSalleRepository;

    @Test
    void initialiserTarifsDeDemonstrationManquants_creeTousLesTypesEtNeRemplacePasLesModifications() {
        tarifService.initialiserTarifsDeDemonstrationManquants();
        tarifService.modifierTarif(TypeSalle.BOX_INDIVIDUEL,
                new TarifUpdateRequest(new BigDecimal("12.500"), new BigDecimal("60.000")));

        tarifService.initialiserTarifsDeDemonstrationManquants();

        assertThat(tarifService.listerTarifs()).hasSize(TypeSalle.values().length);
        assertThat(tarifService.trouverParType(TypeSalle.BOX_INDIVIDUEL).tarifHoraire())
                .isEqualByComparingTo("12.500");
        assertThat(tarifService.trouverParType(TypeSalle.SALLE_DE_REUNION).tarifJournalier())
                .isEqualByComparingTo("180.000");
        assertThat(tarifSalleRepository.findAll()).hasSize(TypeSalle.values().length);
    }
}
