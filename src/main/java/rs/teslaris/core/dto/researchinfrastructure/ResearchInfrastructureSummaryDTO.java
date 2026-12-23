package rs.teslaris.core.dto.researchinfrastructure;

import java.util.List;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

public record ResearchInfrastructureSummaryDTO(
    Integer id,
    List<MultilingualContentDTO> name,
    String kind
) {
}
