package br.com.orlandoburli.procurement.service;

import java.util.List;

import org.springframework.web.accept.ApiVersionStrategy;
import org.springframework.web.accept.DefaultApiVersionStrategy;
import org.springframework.web.accept.SemanticApiVersionParser;

/** The same versioning rules as application.yaml. */
final class ApiVersions {

    private ApiVersions() {
    }

    static ApiVersionStrategy strategy() {
        var parser = new SemanticApiVersionParser();
        var strategy = new DefaultApiVersionStrategy(
                List.of(request -> request.getHeader("API-Version")), parser, false, "1", false, null, null);
        strategy.addSupportedVersion("1", "2");
        return strategy;
    }
}
