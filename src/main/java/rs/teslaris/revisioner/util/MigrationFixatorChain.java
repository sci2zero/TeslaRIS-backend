package rs.teslaris.revisioner.util;

import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;
import rs.teslaris.revisioner.model.MigrationFixatorStepEvent;
import rs.teslaris.revisioner.model.fixator.DataQualityFixatorPipeline;
import rs.teslaris.revisioner.repository.DataQualityFixatorPipelineRepository;
import rs.teslaris.revisioner.service.interfaces.DataQualityFixatorRunService;

@Component
@RequiredArgsConstructor
@Slf4j
public class MigrationFixatorChain {

    private final DataQualityFixatorPipelineRepository pipelineRepository;

    private final DataQualityFixatorRunService fixatorRunService;

    private final AssessmentChainTracker assessmentChainTracker;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final MigrationFollowUpGate followUpGate;


    @Async
    @EventListener
    public void handle(MigrationFixatorStepEvent event) {
        List<String> remaining;

        try {
            remaining = Objects.nonNull(event.remainingPipelineNames())
                ? event.remainingPipelineNames()
                : selectPipelines(event);
        } catch (Exception e) {
            log.error("Unable to load the fixator pipelines of migration run {}.",
                event.runId(), e);
            followUpGate.release(event.runId(), "fixators failed to load");
            return;
        }

        if (remaining.isEmpty()) {
            log.info("Fixator chain of migration run {} finished.", event.runId());
            followUpGate.release(event.runId(), "fixators finished");
            return;
        }

        var pipelineName = remaining.getFirst();
        var next = List.copyOf(remaining.subList(1, remaining.size()));

        var chainId = assessmentChainTracker.open(assessed -> {
            log.info("Fixator pipeline '{}' of migration run {} finished, {} reassessment(s) " +
                "done, {} pipeline(s) left.", pipelineName, event.runId(), assessed, next.size());
            applicationEventPublisher.publishEvent(new MigrationFixatorStepEvent(
                event.runId(), event.assessedSince(), event.userId(),
                event.migratedEntityTypes(), next));
        });

        try {
            log.info("Running fixator pipeline '{}' after migration run {}.", pipelineName,
                event.runId());
            fixatorRunService.runPipelineForMigration(pipelineName, event.assessedSince(),
                event.userId(), chainId);
        } catch (Exception e) {
            log.error("Fixator pipeline '{}' failed after migration run {}.", pipelineName,
                event.runId(), e);
        } finally {
            assessmentChainTracker.complete(chainId);
        }
    }

    private List<String> selectPipelines(MigrationFixatorStepEvent event) {
        var pipelines = pipelineRepository
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc();

        var selected = pipelines.stream()
            .filter(pipeline -> matchesMigratedType(pipeline, event.migratedEntityTypes()))
            .map(DataQualityFixatorPipeline::getPipelineName)
            .toList();

        var skipped = pipelines.stream()
            .map(DataQualityFixatorPipeline::getPipelineName)
            .filter(name -> !selected.contains(name))
            .toList();

        log.info("Migration run {} of type {} selected fixator pipelines {}, skipped {}.",
            event.runId(), event.migratedEntityTypes(), selected, skipped);

        return selected;
    }

    private boolean matchesMigratedType(DataQualityFixatorPipeline pipeline,
                                        List<String> migratedEntityTypes) {
        var filter = pipeline.getMigratedTypeFilter();
        if (Objects.isNull(filter) || filter.isEmpty() || Objects.isNull(migratedEntityTypes) ||
            migratedEntityTypes.isEmpty()) {
            return true;
        }

        return migratedEntityTypes.stream().anyMatch(filter::contains);
    }
}
