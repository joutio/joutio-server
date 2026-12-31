package com.joutio.progression.configuration;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code zone} : où commence un jour joué. */
@ConfigurationProperties("joutio.progression")
public record ProgressionProperties(@DefaultValue("Europe/Paris") ZoneId zone) {

    public LocalDate dayOf(Instant instant) {
        return instant.atZone(zone).toLocalDate();
    }
}
