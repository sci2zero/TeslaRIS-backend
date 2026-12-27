package rs.teslaris.core.dto.document;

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
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ResearchAreaHierarchyDTO;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.dto.person.ContactDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PostalAddressDTO;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PersonContributionDTO {

    private Integer id;

    private Integer personId;

    @NotNull(message = "You have to provide a contribution description.")
    private List<MultilingualContentDTO> contributionDescription;

    @NotNull(message = "You have to specify an order number.")
    @Positive(message = "Order number must be a positive number.")
    private Integer orderNumber;

    private List<Integer> institutionIds;

    @NotNull(message = "You have to provide a display affiliation statement.")
    private List<MultilingualContentDTO> displayAffiliationStatement;

    private PersonNameDTO personName;

    private PostalAddressDTO postalAddress;

    private ContactDTO contact;

    // only for responses
    private List<List<MultilingualContentDTO>> displayInstitutionNames = new ArrayList<>();

    private Boolean favorite;

    @Valid
    private List<MultilingualContentDTO> keywords = new ArrayList<>();

    @NotNull(message = "You have to provide research area IDs.")
    private Set<Integer> researchAreasId = new HashSet<>();

    @Valid
    private List<SdgGoalScoreDTO> sdgs;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    private Set<String> uris = new HashSet<>();

    private Boolean isMainContributor;

    private Boolean isInvitedContributor;

    private List<ResearchAreaHierarchyDTO> researchAreas = new ArrayList<>();

}
