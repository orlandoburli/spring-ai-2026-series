package br.com.orlandoburli.procurement.component.mcp;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.component.answer.AskResponseMapper;
import br.com.orlandoburli.procurement.component.chat.SessionIds;
import br.com.orlandoburli.procurement.component.ratelimit.Rejections;
import br.com.orlandoburli.procurement.config.ModelProperties;
import br.com.orlandoburli.procurement.exception.AllowanceExceededException;
import br.com.orlandoburli.procurement.model.chat.McpAnswer;
import br.com.orlandoburli.procurement.service.AskService;

/** The whole /answer pipeline as one tool: the only one that calls a model. */
@Component
@Profile("!worker & !ingest")
@PreAuthorize("hasAuthority('SCOPE_procurement.ask')")
public class AskMcpTool {

    private final AskService asks;
    private final ModelProperties models;

    private final Rejections rejections;

    public AskMcpTool(AskService asks, ModelProperties models, Rejections rejections) {
        this.asks = asks;
        this.models = models;
        this.rejections = rejections;
    }

    @McpTool(name = "ask",
            description = "Ask a question about Brazilian public procurement, in English. "
                    + "Returns an answer with its sources.",
            generateOutputSchema = true, annotations = @McpTool.McpAnnotations(readOnlyHint = true))
    public McpAnswer ask(@McpToolParam(description = "The question") String question) {
        try {
            var metered = asks.answer(question, models.resolve(null), SessionIds.resolve(null));
            return McpAnswer.of(AskResponseMapper.map(metered));
        }
        catch (AllowanceExceededException e) {
            rejections.count(e, "mcp");
            throw e;
        }
    }
}
