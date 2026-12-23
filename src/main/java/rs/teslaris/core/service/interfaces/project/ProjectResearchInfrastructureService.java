package rs.teslaris.core.service.interfaces.project;

import java.util.List;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;

public interface ProjectResearchInfrastructureService {

    List<ProjectResearchInfrastructureDTO> readLinksForResearchInfrastructure(
        Integer researchInfrastructureId);

    List<ProjectResearchInfrastructureDTO> readLinksForProject(Integer projectId);

    ProjectResearchInfrastructureDTO addLink(Integer researchInfrastructureId,
                                             ProjectResearchInfrastructureDTO dto);

    void updateLink(Integer researchInfrastructureId, Integer linkId,
                    ProjectResearchInfrastructureDTO dto);

    void deleteLink(Integer researchInfrastructureId, Integer linkId);

    ProjectResearchInfrastructureDTO addLinkForProject(Integer projectId,
                                                       ProjectResearchInfrastructureDTO dto);

    void updateLinkForProject(Integer projectId, Integer linkId,
                              ProjectResearchInfrastructureDTO dto);

    void deleteLinkForProject(Integer projectId, Integer linkId);

    DocumentFileResponseDTO addProof(Integer researchInfrastructureId, Integer linkId,
                                     DocumentFileDTO proof);

    DocumentFileResponseDTO updateProof(Integer researchInfrastructureId, Integer linkId,
                                        DocumentFileDTO proof);

    void deleteProof(Integer researchInfrastructureId, Integer linkId, Integer proofId);

    List<FundingPartDTO> readAvailableFundingParts(Integer projectId, Integer linkId);
}
