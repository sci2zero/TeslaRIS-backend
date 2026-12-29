package rs.teslaris.core.dto.commontypes;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;
import rs.teslaris.core.annotation.ValidFlexibleDate;

@ValidFlexibleDate
public record FlexibleDateDTO(
    @NotNull(message = "Year must be present.")
    @Positive(message = "Year must be a positive number")
    Integer year,

    @Positive(message = "Month must be a positive number")
    @Max(value = 12, message = "Month must not be greater than 12.")
    Integer month,

    @Positive(message = "Day must be a positive number")
    Integer day,

    @Null(message = "Free text dates are not supported.")
    String text
) {

    public static final Comparator<FlexibleDateDTO> COMPONENT_ORDER =
        Comparator.comparing(FlexibleDateDTO::year, Comparator.nullsFirst(Integer::compareTo))
            .thenComparing(FlexibleDateDTO::month, Comparator.nullsFirst(Integer::compareTo))
            .thenComparing(FlexibleDateDTO::day, Comparator.nullsFirst(Integer::compareTo));

    public static FlexibleDateDTO of(LocalDate date) {
        if (Objects.isNull(date)) {
            return null;
        }

        return new FlexibleDateDTO(date.getYear(), date.getMonthValue(), date.getDayOfMonth(),
            null);
    }
}
