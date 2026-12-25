package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;

@Service
public interface PersonResearchInfrastructureContributionService
    extends JPAService<PersonResearchInfrastructureContribution> {

    List<PersonResearchInfrastructureContributionDTO> readContributions(
        Integer researchInfrastructureId);

    List<PersonResearchInfrastructureContributionDTO> readContributionsForPerson(
        Integer personId);

    PersonResearchInfrastructureContributionDTO addContribution(
        Integer researchInfrastructureId, PersonResearchInfrastructureContributionDTO dto);

    void updateContribution(Integer researchInfrastructureId, Integer contributionId,
                            PersonResearchInfrastructureContributionDTO dto);

    void deleteContribution(Integer researchInfrastructureId, Integer contributionId);

    DocumentFileResponseDTO addProof(Integer researchInfrastructureId, Integer contributionId,
                                     DocumentFileDTO proof);

    DocumentFileResponseDTO updateProof(Integer researchInfrastructureId, Integer contributionId,
                                        DocumentFileDTO proof);

    void deleteProof(Integer researchInfrastructureId, Integer contributionId, Integer proofId);
}
