package rs.teslaris.assessment.dto.indicator;

import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;

public record PublicationSeriesIndicatorResponseDTO(
    Integer id,

    Double numericValue,

    Boolean booleanValue,

    String textualValue,

    FlexibleDateDTO dateFrom,

    FlexibleDateDTO dateTo,

    IndicatorResponseDTO indicatorResponse,

    EntityIndicatorSource source,

    String categoryIdentifier,

    String edition
) {
}
