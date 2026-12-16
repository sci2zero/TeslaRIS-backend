package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;

@Service
public interface PersonResearchInfrastructureContributionService
    extends JPAService<PersonResearchInfrastructureContribution> {

    List<PersonResearchInfrastructureContributionDTO> readContributions(
        Integer researchInfrastructureId);

    PersonResearchInfrastructureContributionDTO addContribution(
        Integer researchInfrastructureId, PersonResearchInfrastructureContributionDTO dto);

    void updateContribution(Integer researchInfrastructureId, Integer contributionId,
                            PersonResearchInfrastructureContributionDTO dto);

    void deleteContribution(Integer researchInfrastructureId, Integer contributionId);
}
