package br.com.orlandoburli.procurement.model.ingest;

public record ArticleRange(int from, int to) {

    public boolean contains(int number) {
        return number >= from && number <= to;
    }
}
