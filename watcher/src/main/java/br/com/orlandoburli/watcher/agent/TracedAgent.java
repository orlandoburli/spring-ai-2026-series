package br.com.orlandoburli.watcher.agent;

import java.util.List;
import java.util.Map;

import org.a2aproject.sdk.spec.Artifact;
import org.a2aproject.sdk.spec.Part;
import org.springframework.ai.agent.AbstractAgent;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AgentRun;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.core.ParameterizedTypeReference;

import io.micrometer.context.ContextSnapshot;
import io.micrometer.context.ContextSnapshotFactory;

/**
 * Carries the request's trace into the agent's run. Spring AI Agent 0.8.1 starts every
 * run on a thread of its own, which would begin a new trace.
 */
public class TracedAgent extends AbstractAgent<List<Part<?>>, List<Artifact>> {

    private static final ContextSnapshotFactory SNAPSHOTS = ContextSnapshotFactory.builder().build();

    private final Agent<List<Part<?>>, List<Artifact>> delegate;
    private final ContextSnapshot caller;

    public TracedAgent(Agent<List<Part<?>>, List<Artifact>> delegate) {
        this(delegate, SNAPSHOTS.captureAll());
    }

    private TracedAgent(Agent<List<Part<?>>, List<Artifact>> delegate, ContextSnapshot caller) {
        super(delegate.getName(), "Reviews an agency's contracts", delegate.getInputType(), delegate.getOutputType(),
                Map.of(), ExecutionPipeline.builder().build());
        this.delegate = delegate;
        this.caller = caller;
    }

    @Override
    public AgentRun<List<Artifact>> run(List<Part<?>> input, RunIdentification run, boolean modelStreaming) {
        return new TracedAgent(delegate, SNAPSHOTS.captureAll()).start(input, run, modelStreaming);
    }

    private AgentRun<List<Artifact>> start(List<Part<?>> input, RunIdentification run, boolean modelStreaming) {
        return super.run(input, run, modelStreaming);
    }

    @Override
    protected List<Artifact> execute(List<Part<?>> input, ExecutionContext context) {
        try (var scope = caller.setThreadLocals()) {
            return delegate.nestedResult(input, context, "traced").output();
        }
    }
}
