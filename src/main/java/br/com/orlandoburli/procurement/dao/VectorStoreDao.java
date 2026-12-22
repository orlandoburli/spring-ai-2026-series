package br.com.orlandoburli.procurement.dao;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import br.com.orlandoburli.procurement.model.tool.Contracts;

/** Maintenance of the vector store's rows. */
@Repository
@Profile("ingest")
public class VectorStoreDao {

    private static final Log log = LogFactory.getLog(VectorStoreDao.class);

    private final JdbcClient db;
    private final IngestedFileDao files;

    public VectorStoreDao(JdbcClient db, IngestedFileDao files) {
        this.db = db;
        this.files = files;
    }

    public void deleteNorm(String id) {
        db.sql("DELETE FROM vector_store WHERE metadata->>'norm' = ?").param(id).update();
    }

    /** Part 3 stored the law under source=law-14133; drop those rows once the new ones are in. */
    public void removePart3Rows() {
        boolean replaced = db.sql("SELECT count(*) FROM vector_store WHERE metadata->>'norm' = 'law-14133'")
            .query(Integer.class)
            .single() > 0;
        if (replaced) {
            db.sql("DELETE FROM vector_store WHERE metadata->>'source' = 'law-14133'").update();
            files.forget("law/l14133.htm");
        }
    }

    /**
     * Contracts ingested by part 3 have the signature date only as text. The day number is
     * derived from it in place, which costs no embedding calls.
     */
    public void addSignatureDay() {
        int updated = db.sql("""
            UPDATE vector_store
            SET metadata = (metadata::jsonb || jsonb_build_object('signedOnDay',
                    (metadata->>'signedOn')::date - DATE '1970-01-01'))::json
            WHERE metadata->>'source' = 'pncp'
              AND metadata->>'signedOn' IS NOT NULL
              AND metadata->>'signedOnDay' IS NULL""").update();
        if (updated > 0) {
            log.info("added dataAssinaturaDia to " + updated + " contracts");
        }
    }
}
