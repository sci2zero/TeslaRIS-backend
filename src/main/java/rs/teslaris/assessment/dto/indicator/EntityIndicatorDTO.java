package rs.teslaris.assessment.dto.indicator;


import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EntityIndicatorDTO {

    private Double numericValue;

    private Boolean booleanValue;

    private String textualValue;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    @NotNull(message = "You have to provide indicator ID.")
    @Positive(message = "Indicator ID must be a positive number.")
    private Integer indicatorId;
}
