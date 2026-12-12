package it.vitalegi.pathfinder.config;

import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * L'ordinamento del testo dipende dalla locale del database: i test girano sulla stessa di produzione (locale integrata
 * C.UTF-8: per punto di codice, maiuscole e minuscole di Unicode), vedi stacks/README.md di platform-3.
 */
@QuarkusTest
class DatabaseLocaleTest {

    @Inject
    AgroalDataSource dataSource;

    @Test
    void given_testDatabase_when_localeRead_then_itIsTheBuiltinCUtf8() throws SQLException {
        // given
        String sql = "SELECT datlocprovider::text || ':' || datlocale FROM pg_database WHERE datname = current_database()";

        // when
        String locale = queryString(sql);

        // then: il provider "b" e' quello integrato
        assertThat(locale).isEqualTo("b:C.UTF-8");
    }

    @Test
    void given_textsWithDifferentCase_when_ordered_then_orderedByCodePointAndLowerIsUnicode() throws SQLException {
        // given: con la locale predefinita di PostgreSQL (en_US) l'ordine sarebbe alfa, Zeta, èrica
        String sql = "SELECT string_agg(x, ',' ORDER BY x) || '|' || lower('ÈRICA') FROM (VALUES ('Zeta'), ('alfa'), ('èrica')) AS t(x)";

        // when
        String result = queryString(sql);

        // then
        assertThat(result).isEqualTo("Zeta,alfa,èrica|èrica");
    }

    private String queryString(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {
            resultSet.next();
            return resultSet.getString(1);
        }
    }
}
