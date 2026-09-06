package it.vitalegi.pathfinder.dto;

import java.util.List;

public record PageResponse<T>(List<T> items, String cursor) {
}
