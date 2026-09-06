package it.vitalegi.pathfinder.util;

public class BadCursorException extends RuntimeException {
    public BadCursorException(String message) {
        super(message);
    }

    public BadCursorException(String message, Throwable cause) {
        super(message, cause);
    }
}