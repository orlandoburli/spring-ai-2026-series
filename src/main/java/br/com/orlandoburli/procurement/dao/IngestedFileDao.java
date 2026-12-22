package br.com.orlandoburli.procurement.dao;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The files already embedded. */
@Repository
@Profile("ingest")
public class IngestedFileDao {

    private final JdbcClient db;

    public IngestedFileDao(JdbcClient db) {
        this.db = db;
    }

    public void createTable() {
        db.sql("""
            CREATE TABLE IF NOT EXISTS ingested_file (
                path        text PRIMARY KEY,
                sha256      text NOT NULL,
                documents   int  NOT NULL,
                ingested_at timestamptz NOT NULL DEFAULT now()
            )""").update();
    }

    public boolean isIngested(String path, String fingerprint) {
        return db.sql("SELECT count(*) FROM ingested_file WHERE path = ? AND sha256 = ?")
            .params(path, fingerprint)
            .query(Integer.class)
            .single() > 0;
    }

    public void record(String path, String fingerprint, int documents) {
        db.sql("""
            INSERT INTO ingested_file (path, sha256, documents) VALUES (?, ?, ?)
            ON CONFLICT (path) DO UPDATE
            SET sha256 = excluded.sha256, documents = excluded.documents, ingested_at = now()""")
            .params(path, fingerprint, documents)
            .update();
    }

    public void forget(String path) {
        db.sql("DELETE FROM ingested_file WHERE path = ?").param(path).update();
    }
}
