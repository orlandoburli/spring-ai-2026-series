package br.com.orlandoburli.procurement.config;

/** What a token may do: read contract data, or spend model money. */
public final class Scopes {

    public static final String READ = "SCOPE_procurement.read";
    public static final String ASK = "SCOPE_procurement.ask";

    private Scopes() {
    }
}
