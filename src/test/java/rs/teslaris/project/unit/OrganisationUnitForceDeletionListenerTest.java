package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.applicationevent.FundingReindexRequestEvent;
import rs.teslaris.core.applicationevent.OrganisationUnitForceDeletionEvent;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.project.indexrepository.funding.FundingCallIndexRepository;
import rs.teslaris.project.indexrepository.funding.FundingProgramIndexRepository;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingCall;
import rs.teslaris.project.model.funding.FundingProgram;
import rs.teslaris.project.model.project.OrganisationUnitProjectContribution;
import rs.teslaris.project.repository.funding.FundingCallRepository;
import rs.teslaris.project.repository.funding.FundingProgramRepository;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.project.OrganisationUnitProjectContributionRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.service.impl.project.eventlistener.OrganisationUnitForceDeletionListener;
import rs.teslaris.project.service.interfaces.funding.FundingCallService;
import rs.teslaris.project.service.interfaces.funding.FundingProgramService;

@SpringBootTest
public class OrganisationUnitForceDeletionListenerTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private OrganisationUnitProjectContributionRepository contributionRepository;

    @Mock
    private FundingRepository fundingRepository;

    @Mock
    private FundingCallRepository fundingCallRepository;

    @Mock
    private FundingProgramRepository fundingProgramRepository;

    @Mock
    private FundingCallIndexRepository fundingCallIndexRepository;

    @Mock
    private FundingProgramIndexRepository fundingProgramIndexRepository;

    @Mock
    private FundingCallService fundingCallService;

    @Mock
    private FundingProgramService fundingProgramService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private OrganisationUnitForceDeletionListener listener;


    @Test
    void shouldReplaceTheDeletedInstitutionWithItsName() {
        // Given
        var institution = new OrganisationUnit();
        institution.setId(6);
        institution.setName(
            Set.of(new MultiLingualContent(new LanguageTag(), "Deleted institution", 1)));

        var contribution = new OrganisationUnitProjectContribution();
        contribution.setOrganisationUnit(institution);
        var funding = new Funding();
        funding.setId(5);
        funding.setFunder(institution);
        var program = new FundingProgram();
        program.setFunder(institution);
        var call = new FundingCall();
        call.setFunder(institution);

        when(contributionRepository.findByOrganisationUnitId(6)).thenReturn(List.of(contribution));
        when(fundingRepository.findByFunderId(6)).thenReturn(List.of(funding));
        when(fundingProgramRepository.findByFunderId(6)).thenReturn(List.of(program));
        when(fundingCallRepository.findByFunderId(6)).thenReturn(List.of(call));

        // When
        listener.handleOrganisationUnitForceDeletion(new OrganisationUnitForceDeletionEvent(6));

        // Then
        assertNull(contribution.getOrganisationUnit());
        assertEquals("Deleted institution",
            contribution.getDisplayOrganisationUnit().iterator().next().getContent());
        assertNull(funding.getFunder());
        assertEquals("Deleted institution",
            funding.getDisplayFunder().iterator().next().getContent());
        assertNull(program.getFunder());
        assertNull(call.getFunder());

        var order = inOrder(projectRepository, contributionRepository);
        order.verify(projectRepository).markContributionsOfOrganisationUnitChanged(6);
        order.verify(contributionRepository).findByOrganisationUnitId(6);
        verify(applicationEventPublisher).publishEvent(FundingReindexRequestEvent.forFunding(5));
        verify(fundingProgramService).indexFundingProgram(eq(program), any());
        verify(fundingCallService).indexFundingCall(eq(call), any());
    }
}
