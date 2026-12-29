package rs.teslaris.assessment.dto;

import java.util.List;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;

public record AssessmentRulebookResponseDTO(
    Integer id,

    List<MultilingualContentDTO> name,

    List<MultilingualContentDTO> description,

    FlexibleDateDTO issueDate,

    DocumentFileResponseDTO pdfFile,

    Integer publisherId,

    List<MultilingualContentDTO> publisherName,

    Boolean isDefault
) {
}
