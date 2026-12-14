package rs.teslaris.researchinfrastructure.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import rs.teslaris.core.applicationevent.ResearchInfrastructureReindexingEvent;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureReindexService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Slf4j
public class ResearchInfrastructureReindexServiceImpl
    implements ResearchInfrastructureReindexService {

    private final ResearchInfrastructureService researchInfrastructureService;


    @Override
    public void reindexDatabase(List<EntityType> indexesToRepopulate) {
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        if (indexesToRepopulate.contains(EntityType.RESEARCH_INFRASTRUCTURE)) {
            futures.add(researchInfrastructureService.reindexResearchInfrastructures());
        }

        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        } catch (CompletionException e) {
            log.error("Error during reindexing of research infrastructures. Reason: ", e);
            throw e;
        }
    }

    @Override
    @EventListener
    public void handleResearchInfrastructureReindexingEvent(
        ResearchInfrastructureReindexingEvent event) {
        reindexDatabase(event.indexesToRepopulate());
    }
}
