package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.security.TestSecurity;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.constant.PostStatus;
import it.vitalegi.pathfinder.dto.CreateSocialPostRequest;
import it.vitalegi.pathfinder.dto.SocialPostDto;
import it.vitalegi.pathfinder.service.SocialPostService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** I post per i social richiedono {@link Permission#MANAGE_SOCIAL}: chi legge soltanto riceve 403. */
@QuarkusTest
class SocialPostAccessControlTest {
    @InjectMock
    SocialPostService socialPostService;

    private final UUID postId = UUID.randomUUID();
    private final UUID mediaId = UUID.randomUUID();
    private final SocialPostDto post = new SocialPostDto(postId, "x", "", null, PostStatus.DRAFT, List.of(), List.of());

    @Test
    @TestSecurity(user = "reader", roles = {"PATHFINDER_USER"})
    void given_aReader_when_usingThePosts_then_forbidden() {
        given().when().get("/social/posts").then().statusCode(403);
        given().when().get("/social/posts/" + postId).then().statusCode(403);
        given().contentType(ContentType.JSON).body("{\"mediaIds\":[\"" + mediaId + "\"]}").when().post("/social/posts").then().statusCode(403);
        given().contentType(ContentType.JSON).body("{}").when().put("/social/posts/" + postId).then().statusCode(403);
        given().contentType(ContentType.JSON).body("[\"" + mediaId + "\"]").when().post("/social/posts/" + postId + "/media").then().statusCode(403);
        given().when().delete("/social/posts/" + postId).then().statusCode(403);
        verifyNoInteractions(socialPostService);
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_creatingAPost_then_itIsCreated() {
        when(socialPostService.create(new CreateSocialPostRequest(null, List.of(mediaId)))).thenReturn(post);
        given().contentType(ContentType.JSON).body("{\"mediaIds\":[\"" + mediaId + "\"]}").when().post("/social/posts").then().statusCode(200).body("title", org.hamcrest.Matchers.equalTo("x"));
        verify(socialPostService).create(new CreateSocialPostRequest(null, List.of(mediaId)));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_addingMedia_then_theyAreAdded() {
        when(socialPostService.addMedia(postId, List.of(mediaId))).thenReturn(post);
        given().contentType(ContentType.JSON).body("[\"" + mediaId + "\"]").when().post("/social/posts/" + postId + "/media").then().statusCode(200);
        verify(socialPostService).addMedia(postId, List.of(mediaId));
    }

    @Test
    @TestSecurity(user = "admin", roles = {Authorization.ADMIN_GROUP})
    void given_anAdmin_when_deletingAPost_then_itIsDeleted() {
        given().when().delete("/social/posts/" + postId).then().statusCode(204);
        verify(socialPostService).delete(postId);
    }
}
