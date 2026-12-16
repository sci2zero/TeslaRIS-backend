package rs.teslaris.project.service.impl.project.eventlistener;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.project.repository.project.ProjectResearchInfrastructureRepository;

@Component
@RequiredArgsConstructor
public class ProjectResearchInfrastructureListener {

    private final ProjectResearchInfrastructureRepository projectResearchInfrastructureRepository;


    // Synchronous, so the links are deleted in the same transaction as the infrastructure.
    @EventListener
    public void handleResearchInfrastructureDeletion(ResearchInfrastructureDeletedEvent event) {
        projectResearchInfrastructureRepository.deleteAllForResearchInfrastructure(
            event.researchInfrastructureId());
    }
}
