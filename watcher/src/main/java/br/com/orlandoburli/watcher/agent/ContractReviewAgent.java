package br.com.orlandoburli.watcher.agent;

import java.util.Map;

import org.springframework.ai.agent.AbstractAgent;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.watcher.model.ReviewReport;
import br.com.orlandoburli.watcher.model.ReviewRequest;
import br.com.orlandoburli.watcher.service.ReviewService;

/** The review as a Spring AI agent: typed input, typed output, no chat loop of its own. */
@Component
public class ContractReviewAgent extends AbstractAgent<ReviewRequest, ReviewReport> {

    private final ReviewService reviews;

    public ContractReviewAgent(ReviewService reviews) {
        super("contract-watcher", "Reviews an agency's contracts",
                ParameterizedTypeReference.forType(ReviewRequest.class),
                ParameterizedTypeReference.forType(ReviewReport.class), Map.of(), ExecutionPipeline.builder().build());
        this.reviews = reviews;
    }

    @Override
    protected ReviewReport execute(ReviewRequest request, ExecutionContext context) {
        return reviews.review(request);
    }
}
