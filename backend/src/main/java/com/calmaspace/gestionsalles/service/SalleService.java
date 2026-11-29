package com.calmaspace.gestionsalles.service;

import com.calmaspace.gestionsalles.dto.SalleRequest;
import com.calmaspace.gestionsalles.exception.NomSalleDejaUtiliseException;
import com.calmaspace.gestionsalles.exception.SalleIntrouvableException;
import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * Service métier dédié à la gestion des salles.
 */
@Service
public class SalleService {

    private final SalleRepository salleRepository;

    public SalleService(SalleRepository salleRepository) {
        this.salleRepository = salleRepository;
    }

    /**
     * Récupère toutes les salles triées par nom avec leurs caractéristiques.
     */
    @Transactional(readOnly = true)
    public List<Salle> listerToutes() {
        return salleRepository.findAllByOrderByNomAsc();
    }

    /**
     * Récupère une salle par son identifiant ou lève une exception 404.
     */
    @Transactional(readOnly = true)
    public Salle trouverParId(Long id) {
        return salleRepository.findById(id)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));
    }

    /**
     * Met à jour les caractéristiques d'une salle existante en vérifiant l'unicité du nom.
     */
    @Transactional
    public Salle modifier(Long id, SalleRequest request) {
        Salle salle = salleRepository.findById(id)
                .orElseThrow(() -> new SalleIntrouvableException("Salle introuvable"));

        String nomNettoye = request.nom().trim();
        if (salleRepository.existsByNomIgnoreCaseAndIdNot(nomNettoye, id)) {
            throw new NomSalleDejaUtiliseException("Une salle porte déjà ce nom");
        }

        salle.setNom(nomNettoye);
        salle.setType(request.type());
        salle.setCapacite(request.capacite());
        salle.setEquipements(new LinkedHashSet<>(request.equipements()));
        salle.setActive(request.active());

        return salleRepository.save(salle);
    }
}
