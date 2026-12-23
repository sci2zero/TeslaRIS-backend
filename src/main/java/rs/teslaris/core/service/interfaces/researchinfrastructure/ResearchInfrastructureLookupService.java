package rs.teslaris.core.service.interfaces.researchinfrastructure;

import java.util.Collection;
import java.util.List;
import rs.teslaris.core.dto.researchinfrastructure.ResearchInfrastructureSummaryDTO;

public interface ResearchInfrastructureLookupService {

    boolean exists(Integer researchInfrastructureId);

    List<ResearchInfrastructureSummaryDTO> findSummaries(
        Collection<Integer> researchInfrastructureIds);
}
