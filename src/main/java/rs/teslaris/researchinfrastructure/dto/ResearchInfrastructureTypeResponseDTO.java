package rs.teslaris.researchinfrastructure.dto;

import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

@Getter
@Setter
@NoArgsConstructor
public class ResearchInfrastructureTypeResponseDTO extends ResearchInfrastructureTypeDTO {

    private List<MultilingualContentDTO> superResearchInfrastructureTypeName;
}
