package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.document.PersonContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PersonResearchInfrastructureContributionDTO extends PersonContributionDTO {

    @NotNull(message = "You have to provide a contribution type.")
    private PersonResearchInfrastructureContributionType contributionType;
}
