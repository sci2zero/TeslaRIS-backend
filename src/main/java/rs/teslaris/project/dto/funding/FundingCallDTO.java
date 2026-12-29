package rs.teslaris.project.dto.funding;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ResearchAreaHierarchyDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.funding.FundingType;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FundingCallDTO {

    @Valid
    @NotNull(message = "You have to provide a program name.")
    @NotEmpty(message = "You have to provide a program name.")
    private List<MultilingualContentDTO> name;

    private List<MultilingualContentDTO> description = new ArrayList<>();

    private List<MultilingualContentDTO> objectives = new ArrayList<>();

    private List<MultilingualContentDTO> nameAbbreviation = new ArrayList<>();

    private List<MultilingualContentDTO> keywords = new ArrayList<>();

    private Set<Integer> researchAreasId = new HashSet<>();

    private Integer fundingProgramId;

    private Integer funderId;

    @NotNull(message = "You have to provide funding types.")
    private Set<FundingType> fundingTypes = new HashSet<>();

    @NotNull(message = "You have to provide contributors list.")
    @Valid
    private List<PersonFundingCallContributionDTO> contributors = new ArrayList<>();

    private MonetaryAmountDTO monetaryAmount;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    private Set<String> uris = new HashSet<>();

    private Boolean oaMandated;

    private String oaMandateUrl;

    // Used only for responses
    private Integer id;

    private List<DocumentFileResponseDTO> fileItems = new ArrayList<>();

    private List<ResearchAreaHierarchyDTO> researchAreas = new ArrayList<>();

    private List<MultilingualContentDTO> fundingProgramName = new ArrayList<>();

    private List<MultilingualContentDTO> funderName = new ArrayList<>();
}
