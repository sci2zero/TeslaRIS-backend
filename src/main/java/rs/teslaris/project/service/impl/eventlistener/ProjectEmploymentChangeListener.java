package rs.teslaris.project.service.impl.eventlistener;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.PersonEmploymentOUHierarchyStructureChangedEvent;
import rs.teslaris.project.repository.project.PersonProjectContributionRepository;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@Component
@RequiredArgsConstructor
public class ProjectEmploymentChangeListener {

    private final PersonProjectContributionRepository personProjectContributionRepository;

    private final ProjectService projectService;


    @Async("taskExecutor")
    @EventListener
    public void handlePersonEmploymentOUHierarchyStructureChangedEvent(
        PersonEmploymentOUHierarchyStructureChangedEvent event) {
        personProjectContributionRepository.findProjectIdsByPersonId(event.getPersonId())
            .forEach(projectService::refreshProjectIndex);
    }
}
