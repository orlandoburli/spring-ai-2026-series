package br.com.orlandoburli.procurement.eval.judge;

import java.util.List;

/** One answer labelled by hand: {@code good}, {@code wrong} or {@code evasive}. */
public record JudgeLabel(String id, String label, String question, List<String> evidence, String answer) {
}
