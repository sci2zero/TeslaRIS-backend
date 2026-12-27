package rs.teslaris.sdg.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import rs.teslaris.core.model.commontypes.ScheduledTaskMetadata;
import rs.teslaris.core.model.commontypes.ScheduledTaskType;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.repository.commontypes.ScheduledTaskMetadataRepository;
import rs.teslaris.core.service.impl.commontypes.ScheduledTaskRestoration;
import rs.teslaris.core.service.impl.commontypes.ScheduledTasksRestorer;
import rs.teslaris.core.service.interfaces.commontypes.TaskManagerService;
import rs.teslaris.core.util.SchedulingTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledSdgTasksRestorer {

    private final SdgBackfillService sdgBackfillService;

    private final ScheduledTaskMetadataRepository metadataRepository;

    private final TaskManagerService taskManagerService;

    private final ObjectMapper objectMapper;

    private final ScheduledTaskRestoration taskRestoration;


    @EventListener(ApplicationReadyEvent.class)
    protected void restoreTasksOnStartup() {
        List<ScheduledTaskMetadata> allMetadata = metadataRepository.findTasksByTypes(
            List.of(ScheduledTaskType.SDG_CLASSIFICATION_BACKFILL));

        for (var metadata : allMetadata) {
            try {
                synchronized (ScheduledTasksRestorer.lock) {
                    SchedulingTime.restoreInZone(
                        SchedulingTime.zoneFromMetadata(metadata.getMetadata()),
                        metadata.getTimeToRun(),
                        () -> taskRestoration.restoreOne(
                            () -> restoreTaskFromMetadata(metadata)));
                }
            } catch (Exception e) {
                log.error("Failed to restore SDG classification scheduled task: {}",
                    metadata.getTaskId(), e);
            }
        }
    }

    private void restoreTaskFromMetadata(ScheduledTaskMetadata metadata) {
        var targets = objectMapper.convertValue(metadata.getMetadata().get("targets"),
            new TypeReference<ArrayList<SdgClassificationTarget>>() {
            });
        var userId = (Integer) metadata.getMetadata().get("userId");

        sdgBackfillService.scheduleBackfill(nextRunTime(metadata), targets, userId,
            metadata.getRecurrenceType());

        metadataRepository.deleteTaskForTaskId(metadata.getTaskId());
    }

    private Instant nextRunTime(ScheduledTaskMetadata metadata) {
        var timeToRun = metadata.getTimeToRun();

        return timeToRun.isBefore(Instant.now()) ? taskManagerService.findNextFreeExecutionTime()
            : timeToRun;
    }
}
