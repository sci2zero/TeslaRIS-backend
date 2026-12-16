package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureRelationDTO {

    private Integer id;

    @NotNull(message = "You have to provide a relation type.")
    private ResearchInfrastructureRelationType relationType;

    @NotNull(message = "You have to provide a target research infrastructure.")
    private Integer targetResearchInfrastructureId;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    @Valid
    private List<MultilingualContentDTO> relationDescription = new ArrayList<>();
}
