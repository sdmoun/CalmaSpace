package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Salle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Dépôt Spring Data JPA pour l'accès aux salles.
 */
public interface SalleRepository extends JpaRepository<Salle, Long> {

    /**
     * Retourne toutes les salles triées par nom par ordre alphabétique croissant.
     */
    List<Salle> findAllByOrderByNomAsc();

    /**
     * Vérifie si une salle portant ce nom existe déjà (sans tenir compte de la casse).
     */
    boolean existsByNomIgnoreCase(String nom);

    /**
     * Vérifie si une autre salle (d'identifiant différent) porte déjà ce nom.
     */
    boolean existsByNomIgnoreCaseAndIdNot(String nom, Long id);
}
