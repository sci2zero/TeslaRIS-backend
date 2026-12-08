package rs.teslaris.migrator.service.impl;

import java.time.Instant;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.MigrationRunFinishedEvent;
import rs.teslaris.migrator.model.MigrationItemStatus;
import rs.teslaris.migrator.model.MigrationRun;
import rs.teslaris.migrator.repository.MigrationRecordLogRepository;

@Component
@RequiredArgsConstructor
@Slf4j
public class MigrationRunAnnouncer {

    private final MigrationRecordLogRepository recordLogRepository;

    private final ApplicationEventPublisher applicationEventPublisher;


    public void announce(MigrationRun run) {
        try {
            var createdEntityTypes = recordLogRepository.findCreatedEntityTypes(run.getId());

            // Enumerating is only asked for when the run is small enough to be worth it, as the
            // identifiers are proportional to what the run created.
            var createdEntityIdsByType =
                run.isBackfillOnlyCreated() && !createdEntityTypes.isEmpty()
                    ? recordLogRepository.findTargetIdsByType(run.getId(),
                    MigrationItemStatus.CREATED)
                    : null;

            applicationEventPublisher.publishEvent(new MigrationRunFinishedEvent(
                run.getId(), run.getSource(), createdEntityTypes, createdEntityIdsByType,
                run.getStartedAt(), Objects.requireNonNullElseGet(run.getFinishedAt(),
                Instant::now), run.isFixAfterMigration(), run.getTriggeredByUserId()));
        } catch (Exception e) {
            // The run itself is already finished and recorded, losing the follow-up must not
            // change that.
            log.error("Unable to announce the end of migration run {}.", run.getId(), e);
        }
    }
}
