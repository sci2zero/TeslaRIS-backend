package rs.teslaris.core.dto.funding;

import java.time.LocalDate;

public record FundingPartAttributionDTO(
    Integer fundingPartId,
    Integer fundingId,
    Integer projectId,
    LocalDate fundingDateFrom,
    Double amount,
    String currencyCode
) {
}
