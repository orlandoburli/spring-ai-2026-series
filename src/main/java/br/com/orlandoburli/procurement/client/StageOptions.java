package br.com.orlandoburli.procurement.client;

import java.time.Duration;

/** What a stage sets on its requests. An empty effort leaves the model's default. */
record StageOptions(Duration timeout, String reasoningEffort) {
}
