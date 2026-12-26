package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureCreationServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.OrganisationUnitResearchInfrastructureContributionService;
import rs.teslaris.researchinfrastructure.service.interfaces.PersonResearchInfrastructureContributionService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureCreationServiceTest {

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private PersonResearchInfrastructureContributionService
        personResearchInfrastructureContributionService;

    @Mock
    private OrganisationUnitResearchInfrastructureContributionService
        organisationUnitResearchInfrastructureContributionService;

    @InjectMocks
    private ResearchInfrastructureCreationServiceImpl researchInfrastructureCreationService;


    private void mockCreate(ResearchInfrastructureDTO dto) {
        var saved = new ResearchInfrastructure();
        saved.setId(7);
        when(researchInfrastructureService.createResearchInfrastructure(dto)).thenReturn(saved);
    }

    @Test
    void shouldAddInitialContributionsToCreatedResearchInfrastructure() {
        var person = new PersonResearchInfrastructureContributionDTO();
        var organisation = new OrganisationUnitResearchInfrastructureContributionDTO();
        var dto = new ResearchInfrastructureDTO();
        dto.setPersons(List.of(person));
        dto.setOrganisations(List.of(organisation));
        mockCreate(dto);

        var created = researchInfrastructureCreationService.createResearchInfrastructure(dto);

        assertEquals(7, created.getId());
        verify(personResearchInfrastructureContributionService).addContribution(7, person);
        verify(organisationUnitResearchInfrastructureContributionService)
            .addContribution(7, organisation);
    }

    @Test
    void shouldCreateResearchInfrastructureWithoutContributions() {
        var dto = new ResearchInfrastructureDTO();
        mockCreate(dto);

        researchInfrastructureCreationService.createResearchInfrastructure(dto);

        verify(personResearchInfrastructureContributionService, never())
            .addContribution(any(), any());
        verify(organisationUnitResearchInfrastructureContributionService, never())
            .addContribution(any(), any());
    }
}
