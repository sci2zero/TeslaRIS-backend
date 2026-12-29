package rs.teslaris.sdg.service;

import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgDocumentContributionsChangedEvent;
import rs.teslaris.core.sdg.SdgTextChangedEvent;
import rs.teslaris.sdg.client.SdgClassifierAuthenticationException;
import rs.teslaris.sdg.client.SdgClassifierException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.source.PersonContributionSdgSource;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@Slf4j
@Component
@RequiredArgsConstructor
public class SdgAutoUpdateListener {

    private final SdgClassifierSettings settings;

    private final SdgClassificationGuard guard;

    private final SdgClassifiableSourceRegistry sourceRegistry;

    private final SdgBatchClassifier batchClassifier;

    private final PersonContributionSdgSource personContributionSource;


    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleTextChanged(SdgTextChangedEvent event) {
        if (Objects.isNull(event.entity()) || Objects.isNull(event.entity().getId())) {
            return;
        }

        var entityId = event.entity().getId();
        sourceRegistry.find(event.target()).ifPresent(source -> reclassify(source, entityId));
    }

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleDocumentContributionsChanged(SdgDocumentContributionsChangedEvent event) {
        if (Objects.isNull(event.document()) || Objects.isNull(event.document().getId()) ||
            !settings.isConfigured() || guard.isBackfillActive()) {
            return;
        }

        var ids = personContributionSource.findDocumentContributionIdsWithoutGoals(
            event.document().getId());

        for (var from = 0; from < ids.size(); from += settings.effectiveBatchSize()) {
            var batch =
                ids.subList(from, Math.min(ids.size(), from + settings.effectiveBatchSize()));
            try {
                batchClassifier.classify(personContributionSource, batch);
            } catch (SdgClassifierException e) {
                log.warn("SDG classification of contributions {} of document {} failed: {}", batch,
                    event.document().getId(), e.getMessage());
                return;
            }
        }
    }

    private void reclassify(SdgClassifiableSource source, Integer entityId) {
        var ids = List.of(entityId);

        if (!settings.isConfigured() || guard.isBackfillActive()) {
            source.markMissing(ids);
            return;
        }

        try {
            batchClassifier.classify(source, ids);
        } catch (SdgClassifierAuthenticationException e) {
            log.error("SDG reclassification of {} with ID {} failed: {}", source.target(),
                entityId, e.getMessage());
            source.markMissing(ids);
        } catch (SdgClassifierException e) {
            log.warn("SDG reclassification of {} with ID {} failed: {}", source.target(),
                entityId, e.getMessage());
            source.markMissing(ids);
        }
    }
}
