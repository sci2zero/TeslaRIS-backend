package rs.teslaris.core.dto.funding;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.funding.FundingLocationType;
import rs.teslaris.core.model.funding.FundingType;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FundingDTO {

    private Set<String> internalIdentifiers = new HashSet<>();

    private Set<String> oldIds = new HashSet<>();

    private String importSource;

    private Set<Integer> mergedIds = new HashSet<>();

    private String doi;

    private String grantAgreementId;

    @Positive(message = "Project ID cannot be a negative number.")
    private Integer projectId;

    private List<DocumentFileResponseDTO> agreements = new ArrayList<>();

    private List<FundingPartDTO> fundingParts = new ArrayList<>();

    @Valid
    @NotNull(message = "You have to provide a funding name.")
    @NotEmpty(message = "You have to provide a funding name.")
    private List<MultilingualContentDTO> name;

    private List<MultilingualContentDTO> description = new ArrayList<>();

    private List<MultilingualContentDTO> nameAbbreviation = new ArrayList<>();

    private List<MultilingualContentDTO> keywords = new ArrayList<>();

    private Set<Integer> researchAreasId = new HashSet<>();

    private Set<String> uris = new HashSet<>();

    private Integer fundingCallId;

    private Integer funderId;

    // Used only for responses
    private Integer id;

    private List<MultilingualContentDTO> displayCall = new ArrayList<>();

    private List<MultilingualContentDTO> displayProgram = new ArrayList<>();

    private List<MultilingualContentDTO> displayFunder = new ArrayList<>();

    @NotNull(message = "You have to provide funding types.")
    private Set<FundingType> fundingTypes = new HashSet<>();

    private FundingLocationType fundingLocationType;

    private MonetaryAmountDTO amount;

    private Boolean competitive;

    private Boolean renewable;

    @Valid
    private FlexibleDateDTO dateSubmitted;

    @Valid
    private FlexibleDateDTO dateAwarded;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    private Boolean oaMandated;

    private String oaMandateUrl;

    @Positive(message = "Involvement ID cannot be a negative number.")
    private Integer involvementId;

    private Boolean internalInvestment;

}
