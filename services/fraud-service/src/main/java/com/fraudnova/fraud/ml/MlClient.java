package com.fraudnova.fraud.ml;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** Port to the ML service. An empty result means "no answer"; callers decide how to degrade. */
public interface MlClient {

    /** Used for every transaction. Failures make fraud detection fall back to rules. */
    Optional<MlPrediction> predict(MlFeatures features, Duration timeout);

    /** Interactive (analyst clicked): SHAP explanation of one prediction. */
    Optional<MlExplanation> explain(MlFeatures features, Duration timeout);

    /** Interactive: advisory narrative for one assessed transaction. */
    Optional<MlAssistantResult> assist(MlAssistRequest request, Duration timeout);

    /** Interactive: model version, metrics and training summary. */
    Optional<Map<String, Object>> modelInfo(Duration timeout);
}
