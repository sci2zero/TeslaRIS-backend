package rs.teslaris.sdg.configuration;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Getter
@Component
public class SdgClassifierSettings {

    public static final int MAX_BATCH_SIZE = 16;

    @Value("${sdg-classifier.base-url:}")
    private String baseUrl;

    @Value("${sdg-classifier.api-key:}")
    private String apiKey;

    @Value("${sdg-classifier.nightly-enabled:false}")
    private boolean nightlyEnabled;

    @Value("${sdg-classifier.nightly-budget:10000}")
    private int nightlyBudget;

    @Value("${sdg-classifier.batch-size:16}")
    private int batchSize;

    @Value("${sdg-classifier.read-timeout-ms:60000}")
    private int readTimeoutMillis;

    @Value("${sdg-classifier.on-demand.max-in-flight:1}")
    private int onDemandMaxInFlight;

    @Value("${sdg-classifier.on-demand.retry-after-minutes:30}")
    private int onDemandRetryAfterMinutes;


    public boolean isConfigured() {
        return StringUtils.hasText(baseUrl) && StringUtils.hasText(apiKey);
    }

    public int effectiveBatchSize() {
        return Math.max(1, Math.min(batchSize, MAX_BATCH_SIZE));
    }
}
