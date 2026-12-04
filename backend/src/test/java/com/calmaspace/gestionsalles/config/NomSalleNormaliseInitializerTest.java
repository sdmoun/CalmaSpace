package com.calmaspace.gestionsalles.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US3.1 / GDS-68 : les salles créées avant l'ajout de la colonne nom_normalise
 * (base MySQL existante) doivent être complétées au démarrage.
 */
@DataJpaTest
@Import(NomSalleNormaliseInitializer.class)
class NomSalleNormaliseInitializerTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private NomSalleNormaliseInitializer initializer;

    @Test
    void run_remplitNomNormaliseDesAnciennesSalles() throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        // Simule une ancienne ligne sans nom_normalise
        jdbc.update("INSERT INTO salle (nom, nom_normalise, type, capacite, active) VALUES (?, NULL, ?, ?, ?)",
                " Salle  Ancienne ", "SALLE_DE_GROUPE", 4, true);

        initializer.run();

        String valeur = jdbc.queryForObject(
                "SELECT nom_normalise FROM salle WHERE nom = ?", String.class, " Salle  Ancienne ");
        assertThat(valeur).isEqualTo("salle ancienne");
    }
}
