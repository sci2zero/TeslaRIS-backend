package rs.teslaris.core.dto.funding;

import java.util.List;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

public record FundingDrillDownRowDTO(
    Integer fundingPartId,
    Integer fundingId,
    List<MultilingualContentDTO> fundingName,
    Integer projectId,
    List<MultilingualContentDTO> projectName,
    List<MultilingualContentDTO> partDescription,
    Double amount,
    String currencyCode
) {
}
