package com.calmaspace.gestionsalles.config;

import com.calmaspace.gestionsalles.model.Salle;
import com.calmaspace.gestionsalles.repository.SalleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * US3.1 / GDS-68 : au démarrage, complète la colonne nom_normalise des salles
 * enregistrées avant son apparition (base MySQL déjà existante en ddl-auto=update).
 * Sur une base neuve, aucune ligne n'est concernée et ce composant ne fait rien.
 */
@Component
@Order(0)
public class NomSalleNormaliseInitializer implements CommandLineRunner {

    private final SalleRepository salleRepository;

    public NomSalleNormaliseInitializer(SalleRepository salleRepository) {
        this.salleRepository = salleRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        List<Salle> sallesARemplir = salleRepository.findByNomNormaliseIsNull();
        // On appelle explicitement majNomNormalise() : modifier le champ rend l'entité "sale"
        // pour Hibernate, qui génère alors l'UPDATE.
        sallesARemplir.forEach(Salle::majNomNormalise);
        salleRepository.saveAllAndFlush(sallesARemplir);
    }
}
