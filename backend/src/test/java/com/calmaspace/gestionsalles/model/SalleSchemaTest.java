package com.calmaspace.gestionsalles.model;

import com.calmaspace.gestionsalles.repository.SalleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US3.1 / GDS-68 : vérifie la structure de la table "salle" générée sur une base vide (H2)
 * et la contrainte d'unicité du nom au niveau de la base de données.
 */
@DataJpaTest
class SalleSchemaTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private SalleRepository salleRepository;

    /**
     * Lit les colonnes d'une table via les métadonnées JDBC : nom de colonne -> code java.sql.Types.
     * On compare le code JDBC (portable) plutôt que le libellé, qui varie selon le SGBD
     * (H2 renvoie "CHARACTER VARYING", MySQL "VARCHAR").
     * Les noms sont mis en minuscules car H2 les stocke en majuscules.
     */
    private Map<String, Integer> colonnes(String table) throws Exception {
        Map<String, Integer> resultat = new HashMap<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            try (ResultSet rs = meta.getColumns(null, null, table.toUpperCase(Locale.ROOT), null)) {
                while (rs.next()) {
                    resultat.put(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT),
                            rs.getInt("DATA_TYPE"));
                }
            }
        }
        return resultat;
    }

    /** Colonnes faisant partie d'un index UNIQUE de la table. */
    private Set<String> colonnesUniques(String table) throws Exception {
        Set<String> resultat = new HashSet<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            try (ResultSet rs = meta.getIndexInfo(null, null, table.toUpperCase(Locale.ROOT), true, false)) {
                while (rs.next()) {
                    String colonne = rs.getString("COLUMN_NAME");
                    if (colonne != null) {
                        resultat.add(colonne.toLowerCase(Locale.ROOT));
                    }
                }
            }
        }
        return resultat;
    }

    @Test
    void tableSalle_existeAvecLesColonnesEtTypesAttendus() throws Exception {
        Map<String, Integer> colonnes = colonnes("salle");

        assertThat(colonnes).containsKeys("id", "nom", "nom_normalise", "type", "capacite", "active");
        assertThat(colonnes.get("id")).isEqualTo(Types.BIGINT);
        assertThat(colonnes.get("nom")).isEqualTo(Types.VARCHAR);
        assertThat(colonnes.get("nom_normalise")).isEqualTo(Types.VARCHAR);
        // Hibernate génère un type ENUM SQL (code JDBC OTHER) pour @Enumerated(STRING) ; voir le test
        // typeInconnu_estRefuseParLaBase qui vérifie ce que cela implique.
        assertThat(colonnes.get("type")).isIn(Types.VARCHAR, Types.OTHER);
        assertThat(colonnes.get("capacite")).isEqualTo(Types.INTEGER);
        assertThat(colonnes.get("active")).isEqualTo(Types.BOOLEAN);
    }

    @Test
    void tableSalleEquipement_existePourStockerZeroOuPlusieursEquipements() throws Exception {
        Map<String, Integer> colonnes = colonnes("salle_equipement");

        assertThat(colonnes).containsKeys("salle_id", "equipement");
        assertThat(colonnes.get("salle_id")).isEqualTo(Types.BIGINT);
        assertThat(colonnes.get("equipement")).isEqualTo(Types.VARCHAR);
    }

    @Test
    void nomEtNomNormalise_sontProtegesParUnIndexUniqueEnBase() throws Exception {
        assertThat(colonnesUniques("salle")).contains("nom", "nom_normalise");
    }

    @Test
    void insertionSqlDirecteDUnNomNormaliseEnDouble_estRefuseeParLaBase() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("INSERT INTO salle (nom, nom_normalise, type, capacite, active) VALUES (?, ?, ?, ?, ?)",
                "Salle A", "salle a", "SALLE_DE_GROUPE", 4, true);

        // Le code Java n'intervient pas ici : seule la contrainte de la base peut refuser.
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO salle (nom, nom_normalise, type, capacite, active) VALUES (?, ?, ?, ?, ?)",
                "salle a", "salle a", "SALLE_DE_GROUPE", 6, true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void typeInconnu_estRefuseParLaBase() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO salle (nom, nom_normalise, type, capacite, active) VALUES (?, ?, ?, ?, ?)",
                "Salle X", "salle x", "CUISINE", 4, true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void nomNormalise_estCalculeAutomatiquementALEnregistrement() {
        Salle salle = salleRepository.saveAndFlush(
                new Salle("  Salle   Horizon ", TypeSalle.SALLE_DE_REUNION, 10, Set.of()));

        assertThat(salle.getNomNormalise()).isEqualTo("salle horizon");
    }

    @Test
    void enregistrementDirectParLeRepositoryDUnNomEquivalent_estRefuseParLaBase() {
        salleRepository.saveAndFlush(new Salle("Salle A", TypeSalle.SALLE_DE_GROUPE, 4, Set.of()));

        // Même sans passer par le service, la base refuse " salle a " (casse + espaces différents).
        assertThatThrownBy(() -> salleRepository.saveAndFlush(
                new Salle(" salle a ", TypeSalle.SALLE_DE_GROUPE, 4, Set.of())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void normaliserNom_supprimeEspacesAutourReduitEspacesInternesEtPasseEnMinuscules() {
        assertThat(Salle.normaliserNom("  Salle   A  ")).isEqualTo("salle a");
        assertThat(Salle.normaliserNom("SALLE A")).isEqualTo("salle a");
        assertThat(Salle.normaliserNom(null)).isNull();
    }
}
