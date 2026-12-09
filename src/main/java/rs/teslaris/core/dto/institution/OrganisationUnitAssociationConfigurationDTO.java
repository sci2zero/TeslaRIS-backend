package rs.teslaris.core.dto.institution;

import jakarta.validation.constraints.NotNull;

public record OrganisationUnitAssociationConfigurationDTO(
    @NotNull(message = "You have to specify whether you want to show outputs.")
    Boolean showOutputs,

    @NotNull(message = "You have to specify whether you want to show projects.")
    Boolean showProjects,

    @NotNull(message = "You have to specify whether you want to show research infrastructure.")
    Boolean showResearchInfrastructure,

    @NotNull(message = "You have to specify whether to include by specified affiliation.")
    Boolean includeBySpecifiedAffiliation,

    @NotNull(message =
        "You have to specify whether to include by employment during contribution.")
    Boolean includeByEmploymentDuringContribution,

    @NotNull(message = "You have to specify whether to include by current employment.")
    Boolean includeByCurrentEmployment
) {
}
