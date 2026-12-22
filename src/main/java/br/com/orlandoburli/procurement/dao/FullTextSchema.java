package br.com.orlandoburli.procurement.dao;

import javax.sql.DataSource;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/** Runs db/full-text.sql at startup. Asking for the VectorStore makes its table exist first. */
@Component
@Profile("!worker")
@ConditionalOnProperty(name = "procurement.retrieval.full-text-schema", matchIfMissing = true)
public class FullTextSchema {

    public FullTextSchema(DataSource dataSource, VectorStore vectorStore) {
        new ResourceDatabasePopulator(new ClassPathResource("db/full-text.sql")).execute(dataSource);
    }
}
