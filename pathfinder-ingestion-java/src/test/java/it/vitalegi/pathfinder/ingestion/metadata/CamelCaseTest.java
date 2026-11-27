package it.vitalegi.pathfinder.ingestion.metadata;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CamelCaseTest {

    /** Stessi risultati di to_strict_camel_case del Python: sono i nomi dei tag già nel backend. */
    @ParameterizedTest
    @CsvSource({ //
            "MIMEType, mimeType", //
            "FNumber, fNumber", //
            "ISO, iso", //
            "HDR, hdr", //
            "GainMapVersion, gainMapVersion", //
            "HdrHeadroom, hdrHeadroom", //
            "LensModel, lensModel", //
            "ImageSize, imageSize", //
            "GPSAltitude, gpsAltitude", //
            "Make, make", //
            "ABC1, abc1"})
    void toStrictCamelCase(String input, String expected) {
        assertEquals(expected, CamelCase.toStrictCamelCase(input));
    }
}
