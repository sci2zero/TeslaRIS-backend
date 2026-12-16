package rs.teslaris.researchinfrastructure.service.impl.eventlistener;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.PersonEmploymentOUHierarchyStructureChangedEvent;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Component
@RequiredArgsConstructor
public class ResearchInfrastructureEmploymentChangeListener {

    private final PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    private final ResearchInfrastructureService researchInfrastructureService;


    @Async("taskExecutor")
    @EventListener
    public void handlePersonEmploymentOUHierarchyStructureChangedEvent(
        PersonEmploymentOUHierarchyStructureChangedEvent event) {
        personResearchInfrastructureContributionRepository
            .findResearchInfrastructureIdsByPersonId(event.getPersonId())
            .forEach(researchInfrastructureService::refreshResearchInfrastructureIndex);
    }
}
