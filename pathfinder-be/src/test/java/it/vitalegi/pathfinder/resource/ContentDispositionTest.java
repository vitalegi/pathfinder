package it.vitalegi.pathfinder.resource;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ContentDispositionTest {

    @Test
    void asciiName_onlyFilename() {
        assertEquals("attachment; filename=\"IMG_1.jpg\"", MediaResource.contentDisposition("IMG_1.jpg"));
    }

    @Test
    void nameWithAccentsAndQuotes_asciiFallbackAndUtf8Name() {
        assertEquals("attachment; filename=\"citt_ _b_.jpg\"; filename*=UTF-8''citt%C3%A0%20%22b%22.jpg",
                MediaResource.contentDisposition("città \"b\".jpg"));
    }
}
