package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.service.MediaTrashService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.empty;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Eliminare, ripristinare e vedere il Cestino richiede {@link Permission#DELETE_MEDIA}: chi legge soltanto riceve 403. */
@QuarkusTest
class TrashAccessControlTest {
    @InjectMock
    MediaTrashService mediaTrashService;

    private final UUID mediaId = UUID.randomUUID();

    private String body() {
        return "[\"" + mediaId + "\"]";
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_deleting_then_forbidden() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/delete").then().statusCode(403);
        verifyNoInteractions(mediaTrashService);
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_restoring_then_forbidden() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/restore").then().statusCode(403);
        verifyNoInteractions(mediaTrashService);
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_purging_then_forbidden() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/purge").then().statusCode(403);
        verifyNoInteractions(mediaTrashService);
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_openingTheTrash_then_forbidden() {
        given().when().get("/media/trash").then().statusCode(403);
        verifyNoInteractions(mediaTrashService);
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_deleting_then_theMediaGoesToTheTrash() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/delete").then().statusCode(204);
        verify(mediaTrashService).delete(List.of(mediaId));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_restoring_then_theMediaIsRestored() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/restore").then().statusCode(204);
        verify(mediaTrashService).restore(List.of(mediaId));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_purging_then_theMediaIsPurged() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/purge").then().statusCode(204);
        verify(mediaTrashService).purge(List.of(mediaId));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_openingTheTrash_then_thePageIsReturned() {
        when(mediaTrashService.trash("c1", 30)).thenReturn(new PageResponse<>(List.of(), null));
        given().queryParam("cursor", "c1").queryParam("pageSize", 30).when().get("/media/trash").then().statusCode(200)
                .body("items", empty());
        verify(mediaTrashService).trash("c1", 30);
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anEmptyList_when_deleting_then_badRequest() {
        given().contentType(ContentType.JSON).body("[]").when().post("/media/delete").then().statusCode(400);
        verifyNoInteractions(mediaTrashService);
    }
}
