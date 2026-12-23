package rs.teslaris.core.dto.project;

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
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.model.project.ProjectResearchInfrastructureType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectResearchInfrastructureDTO {

    private Integer id;

    @NotNull(message = "You have to provide a project.")
    private Integer projectId;

    private List<MultilingualContentDTO> projectName = new ArrayList<>();

    private Integer researchInfrastructureId;

    private List<MultilingualContentDTO> researchInfrastructureName = new ArrayList<>();

    private String researchInfrastructureKind;

    @NotNull(message = "You have to provide a relation type.")
    private ProjectResearchInfrastructureType relationType;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    @Valid
    private List<MultilingualContentDTO> relationDescription = new ArrayList<>();

    private Integer providedById;

    private List<MultilingualContentDTO> providedByName = new ArrayList<>();

    private List<Integer> fundingPartIds = new ArrayList<>();

    private List<FundingPartDTO> fundingParts = new ArrayList<>();

    private List<DocumentFileResponseDTO> proofs = new ArrayList<>();
}
