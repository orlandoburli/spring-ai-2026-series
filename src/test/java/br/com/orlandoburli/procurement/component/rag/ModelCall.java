package br.com.orlandoburli.procurement.component.rag;

import java.time.Duration;

record ModelCall(String stage, Duration time, int input, int output) {
}
