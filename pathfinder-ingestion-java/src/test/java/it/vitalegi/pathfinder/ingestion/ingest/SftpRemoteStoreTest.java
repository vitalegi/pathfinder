package it.vitalegi.pathfinder.ingestion.ingest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SftpRemoteStoreTest {

    @Test
    void parentDirs_listsEveryAncestor() {
        assertEquals(List.of("/srv", "/srv/data", "/srv/data/media", "/srv/data/media/v4", "/srv/data/media/v4/preview"), //
                SftpRemoteStore.parentDirs("/srv/data/media/v4/preview/abc.jpg"));
        assertEquals(List.of("media", "media/v4"), SftpRemoteStore.parentDirs("media/v4/abc.jpg"));
    }
}
