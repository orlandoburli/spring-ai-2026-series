package br.com.orlandoburli.procurement.config;

import java.time.ZonedDateTime;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.accept.ApiVersionDeprecationHandler;
import org.springframework.web.accept.StandardApiVersionDeprecationHandler;

/** Version 1 says it is deprecated, and when it goes, in the response headers. */
@Configuration(proxyBeanMethods = false)
@Profile("!worker")
public class ApiVersionConfiguration {

    @Bean
    public ApiVersionDeprecationHandler deprecation(ApiProperties api) {
        var handler = new StandardApiVersionDeprecationHandler();
        handler.configureVersion("1")
            .setDeprecationDate(api.v1Deprecation())
            .setSunsetDate(api.v1Sunset());
        return handler;
    }
}
