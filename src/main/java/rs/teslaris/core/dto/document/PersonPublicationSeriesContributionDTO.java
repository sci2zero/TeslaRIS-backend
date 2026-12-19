package rs.teslaris.core.dto.document;

import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.document.PublicationSeriesContributionType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PersonPublicationSeriesContributionDTO extends PersonContributionDTO {

    private PublicationSeriesContributionType contributionType;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    private Boolean isMainContributor;
}
