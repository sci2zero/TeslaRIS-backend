package rs.teslaris.researchinfrastructure.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.service.interfaces.OrganisationUnitResearchInfrastructureContributionService;
import rs.teslaris.researchinfrastructure.service.interfaces.PersonResearchInfrastructureContributionService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureCreationService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureCreationServiceImpl
    implements ResearchInfrastructureCreationService {

    private final ResearchInfrastructureService researchInfrastructureService;

    private final PersonResearchInfrastructureContributionService
        personResearchInfrastructureContributionService;

    private final OrganisationUnitResearchInfrastructureContributionService
        organisationUnitResearchInfrastructureContributionService;


    @Override
    @Transactional
    public ResearchInfrastructure createResearchInfrastructure(
        ResearchInfrastructureDTO researchInfrastructureDTO) {
        var saved =
            researchInfrastructureService.createResearchInfrastructure(researchInfrastructureDTO);

        researchInfrastructureDTO.getPersons().forEach(contribution ->
            personResearchInfrastructureContributionService.addContribution(saved.getId(),
                contribution));
        researchInfrastructureDTO.getOrganisations().forEach(contribution ->
            organisationUnitResearchInfrastructureContributionService.addContribution(
                saved.getId(), contribution));

        return saved;
    }
}
