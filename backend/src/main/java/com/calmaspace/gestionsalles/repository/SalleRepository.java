package com.calmaspace.gestionsalles.repository;

import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.model.TypeSalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Dépôt Spring Data JPA pour l'accès aux salles.
 */
public interface SalleRepository extends JpaRepository<Salle, Long> {

    /**
     * Retourne toutes les salles triées par nom par ordre alphabétique croissant.
     */
    List<Salle> findAllByOrderByNomAsc();

    /**
     * Retourne les salles actives triées par nom.
     */
    List<Salle> findByActiveTrueOrderByNomAsc();

    /**
     * Retourne une salle uniquement si elle est active.
     */
    Optional<Salle> findByIdAndActiveTrue(Long id);

    /**
     * Recherche les salles actives disponibles pour une date, un créneau horaire et une capacité minimale,
     * avec filtrage optionnel par type de salle.
     */
    @Query("""
            SELECT s FROM Salle s
            WHERE s.active = true
              AND s.capacite >= :personnes
              AND (:type IS NULL OR s.type = :type)
              AND NOT EXISTS (
                  SELECT r.id FROM Reservation r
                  WHERE r.salle = s
                    AND r.date = :date
                    AND r.statut <> com.calmaspace.gestionsalles.model.StatutReservation.ANNULEE
                    AND r.heureDebut < :heureFin
                    AND r.heureFin > :heureDebut
              )
            ORDER BY s.nom ASC
            """)
    List<Salle> findSallesDisponibles(
            @Param("date") LocalDate date,
            @Param("heureDebut") LocalTime heureDebut,
            @Param("heureFin") LocalTime heureFin,
            @Param("personnes") int personnes,
            @Param("type") TypeSalle type
    );

    /**
     * Salles dont le nom normalisé n'a pas encore été calculé (données antérieures à US3.1).
     */
    List<Salle> findByNomNormaliseIsNull();

    /**
     * Vérifie si une salle porte déjà ce nom normalisé (voir {@link Salle#normaliserNom(String)}).
     */
    boolean existsByNomNormalise(String nomNormalise);

    /**
     * Vérifie si une AUTRE salle (d'identifiant différent) porte déjà ce nom normalisé.
     */
           /**
    boolean existsByNomNormaliseAndIdNot(String nomNormalise, Long id);
     * Charge une salle en posant un verrou pessimiste exclusif (SELECT ... FOR UPDATE) sur sa
     * ligne, afin de sérialiser les créations/modifications de réservation concurrentes sur
     * cette même salle (US5.3 CA3). Les autres salles ne sont pas affectées par ce verrou.
     *
     * <p>Requête SQL native (pas de {@code @Lock} JPQL) : Hibernate ajoute automatiquement
     * "FOR UPDATE OF &lt;alias&gt;" pour {@code @Lock(PESSIMISTIC_WRITE)} sur une requête JPQL,
     * une syntaxe que MariaDB ne supporte pas (seul MySQL 8+ la supporte). Écrire le SQL à la
     * main garantit un simple "FOR UPDATE", compatible MySQL et MariaDB, et avec H2 en test.
     */
    @Query(value = "SELECT * FROM salle WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Salle> findByIdForUpdate(@Param("id") Long id);

    /**
     * Vérifie si une salle portant ce nom existe déjà (sans tenir compte de la casse).
     */
    boolean existsByNomIgnoreCase(String nom);

    /**
     * Vérifie si une autre salle (d'identifiant différent) porte déjà ce nom.
     */
    boolean existsByNomIgnoreCaseAndIdNot(String nom, Long id);
}
