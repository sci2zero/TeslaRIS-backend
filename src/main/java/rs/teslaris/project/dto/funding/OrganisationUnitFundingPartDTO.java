package rs.teslaris.project.dto.funding;

import java.time.LocalDate;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;

public record OrganisationUnitFundingPartDTO(
    Integer fundingPartId,
    Integer fundingId,
    Integer projectId,
    LocalDate fundingDateFrom,
    Double amount,
    String currencyCode,
    Integer organisationUnitId
) {

    public FundingPartAttributionDTO toAttribution() {
        return new FundingPartAttributionDTO(fundingPartId, fundingId, projectId,
            fundingDateFrom, amount, currencyCode);
    }
}
