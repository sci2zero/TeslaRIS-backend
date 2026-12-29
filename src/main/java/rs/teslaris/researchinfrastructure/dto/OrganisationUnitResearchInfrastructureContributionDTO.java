package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContributionType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganisationUnitResearchInfrastructureContributionDTO {

    private Integer id;

    private Integer organisationUnitId;

    @Valid
    private List<MultilingualContentDTO> displayOrganisationUnit = new ArrayList<>();

    private List<MultilingualContentDTO> organisationUnitName = new ArrayList<>();

    @Valid
    private List<MultilingualContentDTO> contributionDescription = new ArrayList<>();

    @NotNull(message = "You have to provide a contribution type.")
    private OrganisationUnitResearchInfrastructureContributionType contributionType;

    @NotNull(message = "You have to specify an order number.")
    @Positive(message = "Order number must be a positive number.")
    private Integer orderNumber;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    private Set<String> uris = new HashSet<>();

    private Boolean isMainContributor;

    private Boolean favorite;

    private Integer contactPersonId;

    private PersonNameDTO contactPersonName;

    private List<DocumentFileResponseDTO> proofs = new ArrayList<>();
}
