package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.http.Header;
import it.vitalegi.pathfinder.dto.MediaIngestionDto;
import it.vitalegi.pathfinder.service.MediaIngestionService;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;


@QuarkusTest
class MediaIngestionTest {
    @InjectMock
    MediaIngestionService mediaIngestionService;

    @Test
    void ingest_invalidToken_shouldFail() {
        given() //
                .contentType(ContentType.JSON) //
                .header(new Header("Authorization", "Bearer unknown"))
                .body("{}") //
                .when() //
                .post("/internal/ingest") //
                .then() //
                .statusCode(401);
        verify(mediaIngestionService, never()).ingest(any(MediaIngestionDto.class));
    }

    @Test
    void ingest_validToken_shouldInvokeService() {
        given() //
                .contentType(ContentType.JSON) //
                .header(new Header("Authorization", "Bearer xxx"))
                .body("{}") //
                .when() //
                .post("/internal/ingest") //
                .then() //
                .statusCode(204);

        verify(mediaIngestionService, times(1)).ingest(any(MediaIngestionDto.class));
    }

}