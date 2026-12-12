package br.com.orlandoburli.procurement;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Checks that the application context starts. Building the ChatClient does not call
 * the model, so this test needs no network and no real OpenCode key.
 */
@SpringBootTest(properties = "spring.ai.openai.api-key=test")
class ProcurementAssistantApplicationTests {

    @Test
    void contextLoads() {
    }
}
