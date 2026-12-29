package rs.teslaris.sdg.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.sdg.client.SdgClassifierAuthenticationException;
import rs.teslaris.sdg.client.SdgClassifierClient;
import rs.teslaris.sdg.client.SdgClassifierRequestException;
import rs.teslaris.sdg.client.SdgClassifierUnavailableException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@Slf4j
@Service
@RequiredArgsConstructor
public class SdgNightlyClassificationService {

    private final SdgClassifierSettings settings;

    private final SdgClassifierClient classifierClient;

    private final SdgClassificationGuard guard;

    private final SdgClassifiableSourceRegistry sourceRegistry;

    private final SdgBatchClassifier batchClassifier;


    @Scheduled(cron = "${sdg-classifier.schedule:0 0 2 * * *}")
    public void runNightly() {
        if (!settings.isNightlyEnabled()) {
            return;
        }

        if (!settings.isConfigured()) {
            log.error("Nightly SDG classification is enabled but sdg-classifier.base-url or " +
                "sdg-classifier.api-key is not set.");
            return;
        }

        if (!classifierClient.isHealthy()) {
            log.info("SDG classifier is not healthy, skipping the nightly SDG classification.");
            return;
        }

        if (!guard.tryStartNightly()) {
            log.info("SDG classification is already in progress, skipping the nightly run.");
            return;
        }

        try {
            classifyMissing();
        } finally {
            guard.finishNightly();
        }
    }

    private void classifyMissing() {
        var budget = settings.getNightlyBudget();
        var total = SdgSaveResult.empty();
        var sent = 0;

        log.info("Nightly SDG classification started with a budget of {} entities.", budget);

        try {
            for (var source : sourceRegistry.inRunOrder()) {
                if (budget <= 0) {
                    break;
                }

                var outcome = classifySource(source, budget);
                if (outcome.stopped()) {
                    log.info("Nightly SDG classification stopped for a full backfill.");
                    break;
                }

                budget -= outcome.sent();
                sent += outcome.sent();
                total = total.plus(outcome.result());
            }
        } catch (SdgClassifierAuthenticationException e) {
            log.error("Nightly SDG classification ended: {}", e.getMessage());
        } catch (SdgClassifierUnavailableException e) {
            log.warn("Nightly SDG classification ended: {}", e.getMessage());
        }

        log.info("Nightly SDG classification finished. Sent: {}, written: {}, unchanged: {}, " +
            "stale: {}.", sent, total.written(), total.unchanged(), total.stale());
    }

    private SourceOutcome classifySource(SdgClassifiableSource source, int budget) {
        var lastId = 0;
        var sent = 0;
        var result = SdgSaveResult.empty();

        while (sent < budget) {
            if (guard.shouldNightlyStop()) {
                return new SourceOutcome(sent, result, true);
            }

            var ids = source.findIdsWithoutGoals(lastId,
                Math.min(settings.effectiveBatchSize(), budget - sent));
            if (ids.isEmpty()) {
                break;
            }

            lastId = ids.get(ids.size() - 1);
            sent += ids.size();

            try {
                result = result.plus(batchClassifier.classify(source, ids));
            } catch (SdgClassifierRequestException e) {
                log.warn("SDG classification of {} with IDs {} failed: {}", source.target(), ids,
                    e.getMessage());
            }
        }

        return new SourceOutcome(sent, result, false);
    }

    private record SourceOutcome(int sent, SdgSaveResult result, boolean stopped) {
    }
}
