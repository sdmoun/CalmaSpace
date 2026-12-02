package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.TarifResponse;
import com.calmaspace.gestionsalles.dto.TarifUpdateRequest;
import com.calmaspace.gestionsalles.exception.TarifIntrouvableException;
import com.calmaspace.gestionsalles.model.TarifSalle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import com.calmaspace.gestionsalles.repository.TarifSalleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
public class TarifService {

    private static final Map<TypeSalle, TarifUpdateRequest> TARIFS_DE_DEMONSTRATION = Map.of(
            TypeSalle.BOX_INDIVIDUEL, new TarifUpdateRequest(new BigDecimal("10.000"), new BigDecimal("50.000")),
            TypeSalle.SALLE_DE_GROUPE, new TarifUpdateRequest(new BigDecimal("20.000"), new BigDecimal("120.000")),
            TypeSalle.SALLE_DE_REUNION, new TarifUpdateRequest(new BigDecimal("30.000"), new BigDecimal("180.000")),
            TypeSalle.SALLE_DE_FORMATION, new TarifUpdateRequest(new BigDecimal("50.000"), new BigDecimal("300.000"))
    );

    private final TarifSalleRepository tarifSalleRepository;

    public TarifService(TarifSalleRepository tarifSalleRepository) {
        this.tarifSalleRepository = tarifSalleRepository;
    }

    @Transactional(readOnly = true)
    public List<TarifResponse> listerTarifs() {
        return tarifSalleRepository.findAllByOrderByTypeSalleAsc().stream()
                .map(TarifResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TarifResponse trouverParType(TypeSalle typeSalle) {
        return tarifSalleRepository.findByTypeSalle(typeSalle)
                .map(TarifResponse::from)
                .orElseThrow(() -> new TarifIntrouvableException("Aucun tarif configuré pour ce type de salle"));
    }

    @Transactional
    public TarifResponse modifierTarif(TypeSalle typeSalle, TarifUpdateRequest request) {
        TarifSalle tarif = tarifSalleRepository.findByTypeSalle(typeSalle)
                .orElseGet(() -> new TarifSalle(typeSalle, request.tarifHoraire(), request.tarifJournalier()));
        tarif.setTarifHoraire(request.tarifHoraire());
        tarif.setTarifJournalier(request.tarifJournalier());
        return TarifResponse.from(tarifSalleRepository.save(tarif));
    }

    /** Ajoute des montants de démonstration manquants sans écraser les prix du gérant. */
    @Transactional
    public void initialiserTarifsDeDemonstrationManquants() {
        Arrays.stream(TypeSalle.values()).forEach(type -> {
            if (!tarifSalleRepository.findByTypeSalle(type).isPresent()) {
                TarifUpdateRequest tarifDemo = TARIFS_DE_DEMONSTRATION.get(type);
                tarifSalleRepository.save(new TarifSalle(
                        type, tarifDemo.tarifHoraire(), tarifDemo.tarifJournalier()
                ));
            }
        });
    }
}
