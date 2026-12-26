package it.vitalegi.pathfinder.migration;

import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import it.vitalegi.pathfinder.util.MediaUtil;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V0.0.13: i media salvati con la posizione 0,0 (GPS 0/0 scritto da alcune fotocamere senza segnale) restano senza
 * posizione, tranne quelli con la posizione messa a mano dall'app.
 */
@QuarkusTest
class MediaGpsZeroMigrationTest {

    private static final String MIGRATION = "db/migration/V0.0.13__media-gps-zero.sql";

    @Inject
    AgroalDataSource dataSource;
    @Inject
    MediaUtil mediaUtil;

    @AfterEach
    void cleanup() {
        mediaUtil.cleanup();
    }

    @Test
    void given_mediaAtZeroZero_when_migrated_then_onlyTheAutomaticOnesLoseThePosition() throws Exception {
        // given
        var automatic = mediaUtil.insertMedia();
        var edited = mediaUtil.insertMedia();
        var equator = mediaUtil.insertMedia();
        setGps(automatic, 0, 0, false);
        setGps(edited, 0, 0, true);
        setGps(equator, 0, 32.5, false);

        // when
        execute(readMigration());

        // then
        assertThat(gps(automatic)).isEqualTo("null,null,null");
        assertThat(gps(edited)).isEqualTo("0.0,0.0,5.0");
        assertThat(gps(equator)).isEqualTo("0.0,32.5,5.0");
    }

    private void setGps(UUID mediaId, double latitude, double longitude, boolean edited) throws SQLException {
        execute("UPDATE media SET gps_latitude = " + latitude + ", gps_longitude = " + longitude + ", gps_altitude = 5, gps_edited = "
                + edited + " WHERE media_id = '" + mediaId + "'");
    }

    private String gps(UUID mediaId) throws SQLException {
        try (var c = dataSource.getConnection(); var s = c.createStatement();
             var rs = s.executeQuery("SELECT gps_latitude, gps_longitude, gps_altitude FROM media WHERE media_id = '" + mediaId + "'")) {
            rs.next();
            return rs.getObject(1) + "," + rs.getObject(2) + "," + rs.getObject(3);
        }
    }

    private void execute(String sql) throws SQLException {
        try (var c = dataSource.getConnection(); var s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static String readMigration() throws IOException {
        try (InputStream in = Thread.currentThread().getContextClassLoader().getResourceAsStream(MIGRATION)) {
            assertThat(in).as(MIGRATION).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
