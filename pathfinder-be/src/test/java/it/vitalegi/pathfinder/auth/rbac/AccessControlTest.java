package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.dto.SignedDownloadLinkDto;
import it.vitalegi.pathfinder.service.DownloadLinkService;
import it.vitalegi.pathfinder.service.MediaService;
import it.vitalegi.pathfinder.service.MediaTagService;
import it.vitalegi.pathfinder.service.PicOfTheDayService;
import it.vitalegi.pathfinder.service.TagService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Un utente autenticato che non è in {@link Authorization#ADMIN_GROUP} (senza gruppi o con un gruppo non configurato)
 * riceve 403 su tutte le API dei media, e i servizi non vengono chiamati: non vede nemmeno i media.
 * {@code PATHFINDER_USER} legge e scarica, ma non modifica i tag.
 */
@QuarkusTest
class AccessControlTest {
    @InjectMock
    MediaService mediaService;
    @InjectMock
    MediaTagService mediaTagService;
    @InjectMock
    DownloadLinkService downloadLinkService;
    @InjectMock
    PicOfTheDayService picOfTheDayService;
    @InjectMock
    TagService tagService;

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_searchingMedia_then_forbidden() {
        given().contentType(ContentType.JSON).body("{}").when().post("/media/search").then().statusCode(403);
        verify(mediaService, never()).search(any());
    }

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_readingPicOfTheDay_then_forbidden() {
        given().when().get("/media/pic-of-the-day").then().statusCode(403);
        verifyNoInteractions(picOfTheDayService);
    }

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_readingARandomMediaOrAMediaById_then_forbidden() {
        given().when().get("/media/random").then().statusCode(403);
        given().when().get("/media/" + UUID.randomUUID()).then().statusCode(403);
        verify(mediaService, never()).random();
        verify(mediaService, never()).summary(any());
    }

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_readingTags_then_forbidden() {
        given().when().get("/tags").then().statusCode(403);
        verifyNoInteractions(tagService);
    }

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_signingADownloadLink_then_forbidden() {
        given().contentType(ContentType.JSON).body("[\"" + UUID.randomUUID() + "\"]").when()
                .post("/media/download/link").then().statusCode(403);
        verifyNoInteractions(downloadLinkService);
    }

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_addingATag_then_forbidden() {
        given().contentType(ContentType.JSON)
                .body("{\"mediaId\":\"" + UUID.randomUUID() + "\",\"namespace\":\"n\",\"name\":\"t\",\"value\":\"v\"}")
                .when().post("/media/tag").then().statusCode(403);
        verifyNoInteractions(mediaTagService);
    }

    @Test
    @TestSecurity(user = "no-groups", roles = {})
    void given_aUserWithoutGroups_when_removingATag_then_forbidden() {
        given().contentType(ContentType.JSON)
                .body("{\"mediaId\":\"" + UUID.randomUUID() + "\",\"tagId\":\"" + UUID.randomUUID() + "\"}")
                .when().delete("/media/tag").then().statusCode(403);
        verifyNoInteractions(mediaTagService);
    }

    @Test
    @TestSecurity(user = "other-group", roles = {"PATHFINDER_EDITOR"})
    void given_aUserInAnotherGroup_when_searchingMedia_then_forbidden() {
        given().contentType(ContentType.JSON).body("{}").when().post("/media/search").then().statusCode(403);
        verify(mediaService, never()).search(any());
    }

    @Test
    @TestSecurity(user = "other-group", roles = {"PATHFINDER_EDITOR"})
    void given_aUserInAnotherGroup_when_readingPicOfTheDay_then_forbidden() {
        given().when().get("/media/pic-of-the-day").then().statusCode(403);
        verifyNoInteractions(picOfTheDayService);
    }

    @Test
    @TestSecurity(user = "other-group", roles = {"PATHFINDER_EDITOR"})
    void given_aUserInAnotherGroup_when_readingTags_then_forbidden() {
        given().when().get("/tags").then().statusCode(403);
        verifyNoInteractions(tagService);
    }

    @Test
    @TestSecurity(user = "other-group", roles = {"PATHFINDER_EDITOR"})
    void given_aUserInAnotherGroup_when_signingADownloadLink_then_forbidden() {
        given().contentType(ContentType.JSON).body("[\"" + UUID.randomUUID() + "\"]").when()
                .post("/media/download/link").then().statusCode(403);
        verifyNoInteractions(downloadLinkService);
    }

    @Test
    @TestSecurity(user = "other-group", roles = {"PATHFINDER_EDITOR"})
    void given_aUserInAnotherGroup_when_addingATag_then_forbidden() {
        given().contentType(ContentType.JSON)
                .body("{\"mediaId\":\"" + UUID.randomUUID() + "\",\"namespace\":\"n\",\"name\":\"t\",\"value\":\"v\"}")
                .when().post("/media/tag").then().statusCode(403);
        verifyNoInteractions(mediaTagService);
    }

    @Test
    @TestSecurity(user = "other-group", roles = {"PATHFINDER_EDITOR"})
    void given_aUserInAnotherGroup_when_removingATag_then_forbidden() {
        given().contentType(ContentType.JSON)
                .body("{\"mediaId\":\"" + UUID.randomUUID() + "\",\"tagId\":\"" + UUID.randomUUID() + "\"}")
                .when().delete("/media/tag").then().statusCode(403);
        verifyNoInteractions(mediaTagService);
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_searchingMedia_then_allowed() {
        given().contentType(ContentType.JSON).body("{}").when().post("/media/search").then().statusCode(204);
        verify(mediaService).search(any());
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_signingADownloadLink_then_allowed() {
        when(downloadLinkService.sign(any())).thenReturn(new SignedDownloadLinkDto("ids", 1L, "signature"));
        given().contentType(ContentType.JSON).body("[\"" + UUID.randomUUID() + "\"]").when()
                .post("/media/download/link").then().statusCode(200);
        verify(downloadLinkService).sign(any());
    }

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_addingATag_then_forbidden() {
        given().contentType(ContentType.JSON)
                .body("{\"mediaId\":\"" + UUID.randomUUID() + "\",\"namespace\":\"n\",\"name\":\"t\",\"value\":\"v\"}")
                .when().post("/media/tag").then().statusCode(403);
        verifyNoInteractions(mediaTagService);
    }
}
