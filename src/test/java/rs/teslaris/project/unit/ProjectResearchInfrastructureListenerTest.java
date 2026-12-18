package rs.teslaris.project.unit;

import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectResearchInfrastructureRepository;
import rs.teslaris.project.service.impl.project.eventlistener.ProjectResearchInfrastructureListener;

@ExtendWith(MockitoExtension.class)
public class ProjectResearchInfrastructureListenerTest {

    @Mock
    private ProjectResearchInfrastructureRepository projectResearchInfrastructureRepository;

    @Mock
    private FundingPartRepository fundingPartRepository;

    @InjectMocks
    private ProjectResearchInfrastructureListener projectResearchInfrastructureListener;


    @Test
    void shouldDeleteProjectLinksOfDeletedResearchInfrastructure() {
        projectResearchInfrastructureListener.handleResearchInfrastructureDeletion(
            new ResearchInfrastructureDeletedEvent(5));

        verify(fundingPartRepository)
            .unlinkAllProjectResearchInfrastructuresOfResearchInfrastructure(5);
        verify(projectResearchInfrastructureRepository).deleteAllForResearchInfrastructure(5);
    }
}
