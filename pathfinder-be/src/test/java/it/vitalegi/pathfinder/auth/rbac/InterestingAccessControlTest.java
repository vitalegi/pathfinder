package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.service.MediaInterestingService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** Segnare i media "interessanti" per i social richiede {@link Permission#MANAGE_SOCIAL}: chi legge soltanto riceve 403. */
@QuarkusTest
class InterestingAccessControlTest {
    @InjectMock
    MediaInterestingService mediaInterestingService;

    private final UUID mediaId = UUID.randomUUID();

    private String body() {
        return "[\"" + mediaId + "\"]";
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_marking_then_forbidden() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/interesting/add").then().statusCode(403);
        given().contentType(ContentType.JSON).body(body()).when().post("/media/interesting/remove").then().statusCode(403);
        verifyNoInteractions(mediaInterestingService);
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_marking_then_theMediaIsMarked() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/interesting/add").then().statusCode(204);
        verify(mediaInterestingService).mark(List.of(mediaId));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_unmarking_then_theMarkIsRemoved() {
        given().contentType(ContentType.JSON).body(body()).when().post("/media/interesting/remove").then().statusCode(204);
        verify(mediaInterestingService).unmark(List.of(mediaId));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_markingNoMedia_then_badRequest() {
        given().contentType(ContentType.JSON).body("[]").when().post("/media/interesting/add").then().statusCode(400);
        verifyNoInteractions(mediaInterestingService);
    }
}
