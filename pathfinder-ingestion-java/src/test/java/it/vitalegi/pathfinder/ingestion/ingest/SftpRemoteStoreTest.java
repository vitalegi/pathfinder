package it.vitalegi.pathfinder.ingestion.ingest;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SftpRemoteStoreTest {

    @Test
    void parentDirs_listsEveryAncestor() {
        assertEquals(List.of("/opt", "/opt/stacks", "/opt/stacks/media", "/opt/stacks/media/v4", "/opt/stacks/media/v4/preview"), //
                SftpRemoteStore.parentDirs("/opt/stacks/media/v4/preview/abc.jpg"));
        assertEquals(List.of("media", "media/v4"), SftpRemoteStore.parentDirs("media/v4/abc.jpg"));
    }
}
