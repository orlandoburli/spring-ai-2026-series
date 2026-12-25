package br.com.orlandoburli.procurement.client;

import java.util.function.Supplier;

import br.com.orlandoburli.procurement.model.cost.Stage;

/** The stage of the model call running on this thread, for whoever observes it. */
public final class CurrentStage {

    private static final ScopedValue<Stage> STAGE = ScopedValue.newInstance();

    private CurrentStage() {
    }

    public static <T> T during(Stage stage, Supplier<T> call) {
        return ScopedValue.where(STAGE, stage).call(call::get);
    }

    /** A streamed answer finishes on another thread, and it is the only stage that streams. */
    public static Stage orAnswer() {
        return STAGE.orElse(Stage.ANSWER);
    }
}
