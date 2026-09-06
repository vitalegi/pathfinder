package it.vitalegi.pathfinder.resource;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import it.vitalegi.pathfinder.constant.MediaAssetType;
import it.vitalegi.pathfinder.constant.MediaType;
import it.vitalegi.pathfinder.constant.SortDirection;
import it.vitalegi.pathfinder.dto.MediaAssetDto;
import it.vitalegi.pathfinder.dto.MediaSearchRequestDto;
import it.vitalegi.pathfinder.dto.MediaSummaryDto;
import it.vitalegi.pathfinder.dto.PageResponse;
import it.vitalegi.pathfinder.service.MediaService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;


@QuarkusTest
class MediaResourceTest {
    @InjectMock
    MediaService mediaService;

    @Test
    void search_returnsServiceResponseSerializedAsJson() {
        var mediaId = UUID.randomUUID();
        var takenAt = Instant.parse("2024-06-01T10:00:00Z");

        var mediaAssetId = UUID.randomUUID();
        var asset = new MediaAssetDto(mediaId, mediaAssetId, MediaAssetType.PREVIEW, MediaType.IMAGE, 100, 200, 300L, "image/jpg", "sample1.jpg", "https://example.com/preview.jpg");
        var summary = new MediaSummaryDto(mediaId, "file1", MediaType.IMAGE, 1.0, 2.0, 3.0, takenAt, 1000, 2000, 3000L, 5, "image/png", List.of(asset));
        var serviceResponse = new PageResponse<>(List.of(summary), "next-cursor-value");

        when(mediaService.search(any())).thenReturn(serviceResponse);

        given()
                .contentType(ContentType.JSON)
                .body("{}")
                .when()
                .post("/media/search")
                .then()
                .statusCode(200)
                .body("cursor", org.hamcrest.Matchers.equalTo("next-cursor-value"))
                .body("items[0].mediaId", org.hamcrest.Matchers.equalTo(mediaId.toString()))
                .body("items[0].assets[0].previewUrl", org.hamcrest.Matchers.equalTo("https://example.com/preview.jpg"));
    }

    @Test
    void search_passesFlatFieldsFromRequestBodyToService() {
        var captor = ArgumentCaptor.forClass(MediaSearchRequestDto.class);
        when(mediaService.search(captor.capture())).thenReturn(new PageResponse<>(List.of(), null));

        var requestBody = """
                {
                    "type": "IMAGE",
                    "takenAfter": "2024-01-01T00:00:00Z",
                    "takenBefore": "2024-12-31T00:00:00Z",
                    "minWidth": 100,
                    "maxWidth": 4000,
                    "sortDir": "asc",
                    "cursor": "some-cursor",
                    "pageSize": 30
                }
                """;

        given()
                .contentType(ContentType.JSON)
                .body(requestBody)
                .when()
                .post("/media/search")
                .then()
                .statusCode(200);

        var captured = captor.getValue();
        assertEquals(MediaType.IMAGE, captured.type());
        assertEquals(Instant.parse("2024-01-01T00:00:00Z"), captured.takenAfter());
        assertEquals(Instant.parse("2024-12-31T00:00:00Z"), captured.takenBefore());
        assertEquals(100, captured.minWidth());
        assertEquals(4000, captured.maxWidth());
        assertEquals(SortDirection.ASC, captured.sortDir());
        assertEquals("some-cursor", captured.cursor());
        assertEquals(30, captured.pageSize());
    }

    @Test
    void search_passesTagFiltersFromRequestBodyToService() {
        var captor = ArgumentCaptor.forClass(MediaSearchRequestDto.class);
        when(mediaService.search(captor.capture())).thenReturn(new PageResponse<>(List.of(), null));

        var tagId1 = UUID.randomUUID();
        var tagId2 = UUID.randomUUID();
        var requestBody = """
                {
                    "tagFilters": [
                        { "tagId": "%s", "values": ["Marco", "Giulia"] },
                        { "tagId": "%s", "values": ["Roma"] }
                    ]
                }
                """.formatted(tagId1, tagId2);

        given()
                .contentType(ContentType.JSON)
                .body(requestBody)
                .when()
                .post("/media/search")
                .then()
                .statusCode(200);

        var captured = captor.getValue();
        assertEquals(2, captured.tagFilters().size());
        assertEquals(tagId1, captured.tagFilters().get(0).tagId());
        assertEquals(List.of("Marco", "Giulia"), captured.tagFilters().get(0).values());
        assertEquals(tagId2, captured.tagFilters().get(1).tagId());
        assertEquals(List.of("Roma"), captured.tagFilters().get(1).values());
    }

    @Test
    void search_emptyBody_passesRequestWithAllNullFieldsToService() {
        var captor = ArgumentCaptor.forClass(MediaSearchRequestDto.class);
        when(mediaService.search(captor.capture())).thenReturn(new PageResponse<>(List.of(), null));

        given()
                .contentType(ContentType.JSON)
                .body("{}")
                .when()
                .post("/media/search")
                .then()
                .statusCode(200);

        var captured = captor.getValue();
        assertNull(captured.tagFilters());
        assertNull(captured.type());
        assertNull(captured.cursor());
        assertNull(captured.pageSize());
    }

}