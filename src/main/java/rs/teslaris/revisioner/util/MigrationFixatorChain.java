package rs.teslaris.revisioner.util;

import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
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


    @Async
    @EventListener
    public void handle(MigrationFixatorStepEvent event) {
        var remaining = Objects.nonNull(event.remainingPipelineNames())
            ? event.remainingPipelineNames()
            : pipelineRepository
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc()
            .stream()
            .map(DataQualityFixatorPipeline::getPipelineName)
            .toList();

        if (remaining.isEmpty()) {
            log.info("Fixator chain of migration run {} finished.", event.runId());
            return;
        }

        var pipelineName = remaining.getFirst();
        var next = List.copyOf(remaining.subList(1, remaining.size()));

        var chainId = assessmentChainTracker.open(assessed ->
            applicationEventPublisher.publishEvent(new MigrationFixatorStepEvent(
                event.runId(), event.assessedSince(), event.userId(), next)));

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
}
