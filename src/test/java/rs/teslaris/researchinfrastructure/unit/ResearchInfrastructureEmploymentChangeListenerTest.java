package rs.teslaris.researchinfrastructure.unit;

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
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.impl.eventlistener.ResearchInfrastructureEmploymentChangeListener;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
class ResearchInfrastructureEmploymentChangeListenerTest {

    @Mock
    private PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @InjectMocks
    private ResearchInfrastructureEmploymentChangeListener listener;


    @Test
    void shouldRefreshIndexOfEveryResearchInfrastructureOfPersonWhenEmploymentChanges() {
        // given
        when(personResearchInfrastructureContributionRepository
            .findResearchInfrastructureIdsByPersonId(1)).thenReturn(List.of(10, 20));

        // when
        listener.handlePersonEmploymentOUHierarchyStructureChangedEvent(
            new PersonEmploymentOUHierarchyStructureChangedEvent(1));

        // then
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(10);
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(20);
    }

    @Test
    void shouldRefreshNothingWhenPersonHasNoResearchInfrastructures() {
        // given
        when(personResearchInfrastructureContributionRepository
            .findResearchInfrastructureIdsByPersonId(1)).thenReturn(List.of());

        // when
        listener.handlePersonEmploymentOUHierarchyStructureChangedEvent(
            new PersonEmploymentOUHierarchyStructureChangedEvent(1));

        // then
        verify(researchInfrastructureService, never()).refreshResearchInfrastructureIndex(anyInt());
    }
}
