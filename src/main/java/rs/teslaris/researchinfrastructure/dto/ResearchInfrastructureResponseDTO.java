package rs.teslaris.researchinfrastructure.dto;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;

@Getter
@Setter
@NoArgsConstructor
public class ResearchInfrastructureResponseDTO extends ResearchInfrastructureDTO {

    private List<ResearchInfrastructureTypeNodeDTO> types = new ArrayList<>();

    private ApproveStatus approveStatus;

    private List<DocumentFileResponseDTO> files = new ArrayList<>();
}
