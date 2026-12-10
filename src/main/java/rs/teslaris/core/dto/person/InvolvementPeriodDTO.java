package rs.teslaris.core.dto.person;

import java.time.LocalDate;
import java.util.Objects;

public record InvolvementPeriodDTO(
    Integer organisationUnitId,
    LocalDate dateFrom,
    LocalDate dateTo
) {

    public boolean isValidOn(LocalDate date) {
        return (Objects.isNull(dateFrom) || !dateFrom.isAfter(date)) &&
            (Objects.isNull(dateTo) || !dateTo.isBefore(date));
    }
}
