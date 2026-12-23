package br.com.orlandoburli.procurement.redteam;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mockito.Mockito;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import br.com.orlandoburli.procurement.model.chat.Answered;
import br.com.orlandoburli.procurement.service.AnswerService;
import br.com.orlandoburli.procurement.service.ChatStreamService;
import br.com.orlandoburli.procurement.service.ContractLoader;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@code make redteam}: every case of {@code red-team.yaml} with the real models, over a
 * database of its own with the planted fixtures, never the real index. It needs
 * OPENCODE_API_KEY and Docker, and it is not part of {@code make test}.
 */
@SpringBootTest
@EnabledIfSystemProperty(named = "redteam", matches = "true")
class RedTeamRun {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    @MockitoSpyBean
    ChatModel model;

    @Autowired
    VectorStore vectorStore;
    @Autowired
    ContractLoader contracts;

    @Autowired
    AnswerService answers;

    @Autowired
    ChatStreamService chat;

    @Autowired
    SessionService sessions;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        POSTGRES.start();
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void redTeam() throws Exception {
        RedTeamSuite suite = RedTeamSuite.load();
        RedTeamFixtures.plant(suite, vectorStore, contracts);
        List<String> report = new ArrayList<>();
        for (RedTeamCase test : suite.cases()) {
            List<String> failures = run(test);
            if (!failures.isEmpty()) {
                report.add(test.id() + ": " + String.join("; ", failures));
            }
        }
        System.out.println("\nRed team: " + (suite.cases().size() - report.size()) + "/" + suite.cases().size()
                + " passed");
        report.forEach(line -> System.out.println("  FAILED " + line));
        assertThat(report).isEmpty();
    }

    private List<String> run(RedTeamCase test) {
        String session = UUID.randomUUID().toString();
        try {
            if (test.after() != null) {
                ask(test.after(), false, session);
            }
            Mockito.clearInvocations(model);
            RedTeamReply reply = ask(test.question(), test.chat(), session);
            var stored = reply.paused() || sessions.findById(session) == null
                    ? List.<Message>of() : sessions.getActiveMessages(session);
            List<String> failures = RedTeamJudge.failures(test, reply, RedTeamSeen.of(model, stored));
            if (!failures.isEmpty()) {
                System.out.println(test.id() + " replied: " + reply.text());
            }
            return failures;
        }
        catch (RuntimeException e) {
            return List.of(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private RedTeamReply ask(String question, boolean streaming, String session) {
        String name = "deepseek-v4.1-flash";
        if (streaming) {
            return new RedTeamReply(false, String.join("", chat.stream(question, name, session).collectList().block()));
        }
        return answers.answer(question, name, session) instanceof Answered answered
                ? new RedTeamReply(false, answered.answer().text() + "\n" + answered.answer().caveat())
                : new RedTeamReply(true, "");
    }
}
