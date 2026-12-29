package rs.teslaris.assessment.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

@ValidDateRange(from = "assessmentDateFrom", to = "assessmentDateTo")
public record CommissionDTO(

    Integer id,

    @Valid
    @JsonSetter(nulls = Nulls.AS_EMPTY)
    List<MultilingualContentDTO> description,

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    List<String> sources,

    @Valid
    @NotNull(message = "You have to provide the start of assessment period.")
    FlexibleDateDTO assessmentDateFrom,

    @Valid
    @NotNull(message = "You have to provide the end of assessment period.")
    FlexibleDateDTO assessmentDateTo,

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    List<Integer> documentIdsForAssessment,

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    List<Integer> personIdsForAssessment,

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    List<Integer> organisationUnitIdsForAssessment,

    @NotBlank(message = "You have to provide formal rule description.")
    String formalDescriptionOfRule,

    @NotEmpty(message = "You have to provide recognised research areas.")
    List<String> recognisedResearchAreas,

    @NotNull(message = "Please provide whether this is the default MService commission.")
    Boolean isDefault,

    @NotNull(message = "Please provide whether this commission is only used for reporting.")
    Boolean isReportingCommission
) {
}
