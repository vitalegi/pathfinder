package it.vitalegi.pathfinder.constant;

import java.time.ZoneId;

/**
 * Fuso orario dei confronti per giorno (Pic of the day, Accadde oggi). Le query SQL usano lo stesso valore
 * scritto come letterale ({@code AT TIME ZONE 'Europe/Rome'}): se cambia, va cambiato anche lì.
 */
public final class AppZone {
    public static final ZoneId ROME = ZoneId.of("Europe/Rome");

    private AppZone() {
    }
}
