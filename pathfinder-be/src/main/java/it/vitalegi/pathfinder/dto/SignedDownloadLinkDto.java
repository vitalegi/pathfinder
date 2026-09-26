package it.vitalegi.pathfinder.dto;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public record SignedDownloadLinkDto(String ids, long expires, String signature) {

    public String toQueryString() {
        String encodedIds = URLEncoder.encode(ids, StandardCharsets.UTF_8);
        String encodedSignature = URLEncoder.encode(signature, StandardCharsets.UTF_8);
        return "ids=" + encodedIds + "&expires=" + expires + "&sig=" + encodedSignature;
    }
}