package com.fraudnova.fraud.ml;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Calls the Python FastAPI service. Any failure (down, slow, bad response) returns Optional.empty().
 * Per-transaction scoring (predict) additionally pauses ML calls for 30 seconds after a failure (a minimal circuit
 * breaker) so a dead ML service does not add a timeout to every transaction. Interactive calls made by analysts
 * (explain, assist, modelInfo) bypass the pause: a person is waiting and a single retry is cheap.
 */
@Component
public class HttpMlClient implements MlClient {

    private static final Logger log = LoggerFactory.getLogger(HttpMlClient.class);
    private static final Duration COOL_DOWN = Duration.ofSeconds(30);

    private final String baseUrl;
    private final String apiKey;
    private volatile Instant skipUntil = Instant.EPOCH;

    public HttpMlClient(@Value("${fraud.ml.base-url}") String baseUrl,
                        @Value("${fraud.ml.api-key:}") String apiKey) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
    }

    @Override
    public Optional<MlPrediction> predict(MlFeatures features, Duration timeout) {
        if (Instant.now().isBefore(skipUntil)) {
            return Optional.empty();
        }
        try {
            MlPrediction prediction = client(timeout).post().uri("/predict").contentType(MediaType.APPLICATION_JSON)
                    .body(features).retrieve().body(MlPrediction.class);
            if (prediction == null || prediction.fraudProbability() < 0.0 || prediction.fraudProbability() > 1.0) {
                log.warn("ML service returned an invalid prediction: {}", prediction);
                return Optional.empty();
            }
            return Optional.of(prediction);
        } catch (RuntimeException ex) {
            skipUntil = Instant.now().plus(COOL_DOWN);
            log.warn("ML service unavailable, using rule score only for the next {}s: {}", COOL_DOWN.toSeconds(), ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<MlExplanation> explain(MlFeatures features, Duration timeout) {
        try {
            return Optional.ofNullable(client(timeout).post().uri("/explain").contentType(MediaType.APPLICATION_JSON)
                    .body(features).retrieve().body(MlExplanation.class));
        } catch (RuntimeException ex) {
            log.warn("ML explanation failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<MlAssistantResult> assist(MlAssistRequest request, Duration timeout) {
        try {
            return Optional.ofNullable(client(timeout).post().uri("/assistant/explain-case")
                    .contentType(MediaType.APPLICATION_JSON).body(request).retrieve().body(MlAssistantResult.class));
        } catch (RuntimeException ex) {
            log.warn("AI assistant call failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<Map<String, Object>> modelInfo(Duration timeout) {
        try {
            return Optional.ofNullable(client(timeout).get().uri("/model/info").retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() { }));
        } catch (RuntimeException ex) {
            log.warn("ML model info failed: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    private RestClient client(Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Math.min(timeout.toMillis(), 1000));
        factory.setReadTimeout((int) timeout.toMillis());
        RestClient.Builder builder = RestClient.builder().baseUrl(baseUrl).requestFactory(factory);
        if (apiKey != null && !apiKey.isBlank()) {
            builder.defaultHeader("X-API-Key", apiKey);   // only sent when ML_API_KEY is configured
        }
        return builder.build();
    }
}
