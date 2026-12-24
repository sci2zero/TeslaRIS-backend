package rs.teslaris.assessment.dto.indicator;

import java.util.List;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;

public record EntityIndicatorResponseDTO(
    Integer id,

    Double numericValue,

    Boolean booleanValue,

    String textualValue,

    FlexibleDateDTO dateFrom,

    FlexibleDateDTO dateTo,

    IndicatorResponseDTO indicatorResponse,

    EntityIndicatorSource source,

    List<DocumentFileResponseDTO> proofs
) {
}
