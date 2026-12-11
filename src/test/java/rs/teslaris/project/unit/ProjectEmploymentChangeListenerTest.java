package rs.teslaris.project.unit;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.applicationevent.PersonEmploymentOUHierarchyStructureChangedEvent;
import rs.teslaris.project.repository.project.PersonProjectContributionRepository;
import rs.teslaris.project.service.impl.eventlistener.ProjectEmploymentChangeListener;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@ExtendWith(MockitoExtension.class)
class ProjectEmploymentChangeListenerTest {

    @Mock
    private PersonProjectContributionRepository personProjectContributionRepository;

    @Mock
    private ProjectService projectService;

    @InjectMocks
    private ProjectEmploymentChangeListener listener;


    @Test
    void shouldRefreshIndexOfEveryProjectOfPersonWhenEmploymentChanges() {
        // given
        when(personProjectContributionRepository.findProjectIdsByPersonId(1))
            .thenReturn(List.of(10, 20));

        // when
        listener.handlePersonEmploymentOUHierarchyStructureChangedEvent(
            new PersonEmploymentOUHierarchyStructureChangedEvent(1));

        // then
        verify(projectService).refreshProjectIndex(10);
        verify(projectService).refreshProjectIndex(20);
    }

    @Test
    void shouldRefreshNothingWhenPersonHasNoProjects() {
        // given
        when(personProjectContributionRepository.findProjectIdsByPersonId(1))
            .thenReturn(List.of());

        // when
        listener.handlePersonEmploymentOUHierarchyStructureChangedEvent(
            new PersonEmploymentOUHierarchyStructureChangedEvent(1));

        // then
        verify(projectService, never()).refreshProjectIndex(anyInt());
    }
}
