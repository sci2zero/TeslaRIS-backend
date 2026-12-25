package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.document.PersonContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PersonResearchInfrastructureContributionDTO extends PersonContributionDTO {

    @NotNull(message = "You have to provide a contribution type.")
    private PersonResearchInfrastructureContributionType contributionType;

    private List<DocumentFileResponseDTO> proofs = new ArrayList<>();

    private Integer researchInfrastructureId;

    private List<MultilingualContentDTO> researchInfrastructureName = new ArrayList<>();

    private ResearchInfrastructureKind researchInfrastructureKind;
}
