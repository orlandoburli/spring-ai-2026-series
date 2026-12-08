package br.com.orlandoburli.procurement;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Checks that the application context starts. Building the ChatClient does not call
 * the model, so this test needs no running Ollama.
 */
@SpringBootTest
class ProcurementAssistantApplicationTests {

    @Test
    void contextLoads() {
    }
}
