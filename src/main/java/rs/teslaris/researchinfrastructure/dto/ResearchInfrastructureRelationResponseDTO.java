package rs.teslaris.researchinfrastructure.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureRelationResponseDTO {

    private Integer id;

    private ResearchInfrastructureRelationType relationType;

    // True when the research infrastructure being read is the target of the relation.
    private boolean incoming;

    private Integer relatedResearchInfrastructureId;

    private List<MultilingualContentDTO> relatedResearchInfrastructureName;

    private ResearchInfrastructureKind relatedResearchInfrastructureKind;

    private FlexibleDateDTO dateFrom;

    private FlexibleDateDTO dateTo;

    private List<MultilingualContentDTO> relationDescription;

    private List<DocumentFileResponseDTO> proofs;
}
