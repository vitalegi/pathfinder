package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.service.MediaMetadataService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Modificare i metadati richiede {@link Permission#EDIT_MEDIA}: chi legge soltanto riceve 403. */
@QuarkusTest
class EditMetadataAccessControlTest {
    @InjectMock
    MediaMetadataService mediaMetadataService;

    private final UUID mediaId = UUID.randomUUID();
    private static final String BODY = "{\"takenAt\":\"2025-07-12T16:42:00Z\",\"gps\":null,\"tags\":[]}";

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_editingTheMetadata_then_forbidden() {
        given().contentType(ContentType.JSON).body(BODY).when().put("/media/" + mediaId + "/metadata").then().statusCode(403);
        verifyNoInteractions(mediaMetadataService);
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_editingTheMetadata_then_theMediaIsUpdated() {
        given().contentType(ContentType.JSON).body(BODY).when().put("/media/" + mediaId + "/metadata").then().statusCode(204);
        verify(mediaMetadataService).update(eq(mediaId), any());
    }
}
