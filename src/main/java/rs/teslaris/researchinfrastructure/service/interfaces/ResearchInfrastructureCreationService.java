package rs.teslaris.researchinfrastructure.service.interfaces;

import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;

// Creates a research infrastructure together with its initial contributions.
public interface ResearchInfrastructureCreationService {

    ResearchInfrastructure createResearchInfrastructure(
        ResearchInfrastructureDTO researchInfrastructureDTO);
}
