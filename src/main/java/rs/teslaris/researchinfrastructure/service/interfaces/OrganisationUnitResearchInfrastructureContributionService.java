package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;

@Service
public interface OrganisationUnitResearchInfrastructureContributionService
    extends JPAService<OrganisationUnitResearchInfrastructureContribution> {

    List<OrganisationUnitResearchInfrastructureContributionDTO> readContributions(
        Integer researchInfrastructureId);

    OrganisationUnitResearchInfrastructureContributionDTO addContribution(
        Integer researchInfrastructureId,
        OrganisationUnitResearchInfrastructureContributionDTO dto);

    void updateContribution(Integer researchInfrastructureId, Integer contributionId,
                            OrganisationUnitResearchInfrastructureContributionDTO dto);

    void deleteContribution(Integer researchInfrastructureId, Integer contributionId);
}
