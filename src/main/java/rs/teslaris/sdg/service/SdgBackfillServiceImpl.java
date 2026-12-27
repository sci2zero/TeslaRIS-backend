package rs.teslaris.sdg.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.ScheduledTaskMetadata;
import rs.teslaris.core.model.commontypes.ScheduledTaskType;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.core.service.interfaces.commontypes.TaskManagerService;
import rs.teslaris.sdg.client.SdgClassifierAuthenticationException;
import rs.teslaris.sdg.client.SdgClassifierClient;
import rs.teslaris.sdg.client.SdgClassifierRequestException;
import rs.teslaris.sdg.client.SdgClassifierUnavailableException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.exception.SdgClassificationNotConfiguredException;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@Slf4j
@Service
@RequiredArgsConstructor
public class SdgBackfillServiceImpl implements SdgBackfillService {

    public static final String TASK_ID_PREFIX = "SDG_Classification_Backfill-";

    private final SdgClassifierSettings settings;

    private final SdgClassifierClient classifierClient;

    private final SdgClassificationGuard guard;

    private final SdgClassifiableSourceRegistry sourceRegistry;

    private final SdgBatchClassifier batchClassifier;

    private final TaskManagerService taskManagerService;


    @Override
    public void scheduleBackfill(Instant timeToRun, List<SdgClassificationTarget> targets,
                                 Integer userId, RecurrenceType recurrence) {
        if (!settings.isConfigured()) {
            throw new SdgClassificationNotConfiguredException("sdgClassificationDisabledMessage");
        }

        var orderedTargets = targets.stream()
            .filter(Objects::nonNull)
            .distinct()
            .sorted()
            .toList();

        var taskId = taskManagerService.scheduleTask(
            TASK_ID_PREFIX +
                orderedTargets.stream().map(Enum::name).collect(Collectors.joining("_")) + "-" +
                UUID.randomUUID(),
            timeToRun,
            () -> performBackfill(orderedTargets),
            userId, recurrence);

        var metadata = new HashMap<String, Object>();
        metadata.put("targets", orderedTargets.stream().map(Enum::name).toList());
        metadata.put("userId", userId);

        taskManagerService.saveTaskMetadata(
            new ScheduledTaskMetadata(taskId, timeToRun,
                ScheduledTaskType.SDG_CLASSIFICATION_BACKFILL, metadata, recurrence));
    }

    @Override
    public void performBackfill(List<SdgClassificationTarget> targets) {
        if (Objects.isNull(targets) || targets.isEmpty()) {
            log.warn("No SDG classification target specified, nothing to backfill.");
            return;
        }

        if (!settings.isConfigured()) {
            log.error("SDG classification backfill skipped: sdg-classifier.base-url or " +
                "sdg-classifier.api-key is not set.");
            return;
        }

        if (!classifierClient.isHealthy()) {
            log.error("SDG classification backfill skipped: the SDG classifier is not healthy.");
            return;
        }

        if (!guard.startFullBackfill()) {
            log.warn("An SDG classification backfill is already running, refusing to start " +
                "another one for {}.", targets);
            return;
        }

        try {
            backfill(targets);
        } finally {
            guard.finishFullBackfill();
        }
    }

    private void backfill(List<SdgClassificationTarget> targets) {
        log.info("SDG classification backfill started for {}.", targets);

        try {
            for (var source : sourceRegistry.inRunOrder(targets)) {
                backfillSource(source);
            }
        } catch (SdgClassifierAuthenticationException e) {
            log.error("SDG classification backfill ended: {}", e.getMessage());
            return;
        } catch (SdgClassifierUnavailableException e) {
            log.warn("SDG classification backfill ended: {}", e.getMessage());
            return;
        }

        log.info("SDG classification backfill finished for {}.", targets);
    }

    private void backfillSource(SdgClassifiableSource source) {
        var lastId = 0;
        var sent = 0;
        var failed = 0;
        var total = SdgSaveResult.empty();

        while (true) {
            var ids = source.findAllIds(lastId, settings.effectiveBatchSize());
            if (ids.isEmpty()) {
                break;
            }

            lastId = ids.get(ids.size() - 1);
            sent += ids.size();

            try {
                total = total.plus(batchClassifier.classify(source, ids));
            } catch (SdgClassifierRequestException e) {
                failed += ids.size();
                log.warn("SDG classification of {} with IDs {} failed: {}", source.target(), ids,
                    e.getMessage());
            }
        }

        log.info("SDG classification backfill of {} done. Sent: {}, written: {}, unchanged: {}, " +
                "stale: {}, failed: {}.", source.target(), sent, total.written(), total.unchanged(),
            total.stale(), failed);
    }
}
