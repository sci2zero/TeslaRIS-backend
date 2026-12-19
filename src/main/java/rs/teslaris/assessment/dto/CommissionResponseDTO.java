package rs.teslaris.assessment.dto;

import java.util.List;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

public record CommissionResponseDTO(

    Integer id,

    List<MultilingualContentDTO> description,

    List<String> sources,

    FlexibleDateDTO assessmentDateFrom,

    FlexibleDateDTO assessmentDateTo,

    String formalDescriptionOfRule,

    List<String> recognisedResearchAreas,

    Boolean isDefault,

    Boolean isReportingCommission
) {
}
