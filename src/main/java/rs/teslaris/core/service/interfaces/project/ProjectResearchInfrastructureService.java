package rs.teslaris.core.service.interfaces.project;

import java.util.List;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;

public interface ProjectResearchInfrastructureService {

    List<ProjectResearchInfrastructureDTO> readLinksForResearchInfrastructure(
        Integer researchInfrastructureId);

    ProjectResearchInfrastructureDTO addLink(Integer researchInfrastructureId,
                                             ProjectResearchInfrastructureDTO dto);

    void updateLink(Integer researchInfrastructureId, Integer linkId,
                    ProjectResearchInfrastructureDTO dto);

    void deleteLink(Integer researchInfrastructureId, Integer linkId);
}
