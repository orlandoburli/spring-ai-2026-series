package br.com.orlandoburli.procurement.component.rag;

import java.util.List;

record ComparisonQuestion(String kind, String question, List<String> expected) {
}
