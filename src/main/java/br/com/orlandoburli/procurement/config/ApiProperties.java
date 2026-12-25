package br.com.orlandoburli.procurement.config;

import java.time.ZonedDateTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** The dates of version 1's retirement. */
@ConfigurationProperties("procurement.api")
public record ApiProperties(@DefaultValue("2026-12-25T00:00:00Z") ZonedDateTime v1Deprecation,
        @DefaultValue("2027-06-30T00:00:00Z") ZonedDateTime v1Sunset) {
}
