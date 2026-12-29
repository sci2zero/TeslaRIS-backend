package rs.teslaris.core.dto.person;

import java.time.LocalDate;
import java.util.Objects;
import rs.teslaris.core.model.commontypes.FlexibleDate;

public record InvolvementPeriodDTO(
    Integer organisationUnitId,
    FlexibleDate dateFrom,
    FlexibleDate dateTo
) {

    public InvolvementPeriodDTO(Integer organisationUnitId, Integer fromYear, Integer fromMonth,
                                Integer fromDay, Integer toYear, Integer toMonth,
                                Integer toDay) {
        this(organisationUnitId, date(fromYear, fromMonth, fromDay), date(toYear, toMonth, toDay));
    }

    private static FlexibleDate date(Integer year, Integer month, Integer day) {
        return Objects.isNull(year) ? null : new FlexibleDate(year, month, day);
    }

    public boolean isValidOn(LocalDate date) {
        return FlexibleDate.isActiveOn(dateFrom, dateTo, date);
    }
}
