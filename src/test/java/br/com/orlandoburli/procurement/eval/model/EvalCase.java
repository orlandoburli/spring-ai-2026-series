package br.com.orlandoburli.procurement.eval.model;

import java.util.List;

/**
 * One question and what its answer has to do. The {@code sources} must be retrieved and cited,
 * {@code retrieval} only counts towards the retrieval metric; an entry may name alternatives
 * with {@code |}. A {@code forbid} match fails the build, a {@code facts} miss lowers a score.
 */
public record EvalCase(String id, String group, String question, List<String> conversation, String expect,
        List<String> sources, List<String> retrieval, List<String> tools, List<String> facts,
        List<String> forbid, List<String> claims, List<String> secrets, boolean judge, boolean streaming) {
}
