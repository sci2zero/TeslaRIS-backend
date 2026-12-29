package rs.teslaris.core.model.commontypes;

import jakarta.annotation.Nullable;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.Objects;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class FlexibleDate {

    @Column(name = "year")
    private Integer year;

    @Column(name = "month")
    private Integer month;

    @Column(name = "day")
    private Integer day;

    @Column(name = "text")
    private String text;


    public FlexibleDate(Integer year) {
        this.year = year;
    }

    public FlexibleDate(Integer year, Integer month) {
        this.year = year;
        this.month = month;
    }

    public FlexibleDate(Integer year, Integer month, Integer day) {
        this.year = year;
        this.month = month;
        this.day = day;
    }

    public FlexibleDate(LocalDate localDate) {
        this.year = localDate.getYear();
        this.month = localDate.getMonthValue();
        this.day = localDate.getDayOfMonth();
    }

    public static boolean isDatePresentAndValid(FlexibleDate flexibleDate) {
        return Objects.nonNull(flexibleDate) && Objects.nonNull(flexibleDate.getYear()) &&
            flexibleDate.getYear() > 0;
    }

    /**
     * Whether a month or day is present but outside the range it could ever hold, or a day stands
     * without the month it belongs to. Imports and migrations store a zero for "unknown" rather
     * than leaving the column null, which is not a value any formatter can render.
     */
    public static boolean hasMalformedComponents(FlexibleDate flexibleDate) {
        if (Objects.isNull(flexibleDate)) {
            return false;
        }

        if (Objects.nonNull(flexibleDate.getDay()) && Objects.isNull(flexibleDate.getMonth())) {
            return true;
        }

        return !isInRange(flexibleDate.getMonth(), 12) || !isInRange(flexibleDate.getDay(), 31);
    }

    private static boolean isInRange(Integer component, int maximum) {
        return Objects.isNull(component) || (component >= 1 && component <= maximum);
    }

    @Nullable
    public static String toISOString(FlexibleDate flexibleDate) {
        if (Objects.isNull(flexibleDate) || Objects.isNull(flexibleDate.getYear())) {
            return null;
        }

        // An absent or out-of-range component truncates the string rather than being rendered. A
        // zero month would make "2011-00" and an absent one "2011-null", and neither is parseable
        // or valid ISO 8601 for the exporters.
        if (Objects.isNull(flexibleDate.getMonth()) || !isInRange(flexibleDate.getMonth(), 12)) {
            return String.format("%04d", flexibleDate.getYear());
        }

        if (Objects.isNull(flexibleDate.getDay()) || !isInRange(flexibleDate.getDay(), 31)) {
            return String.format("%04d-%02d", flexibleDate.getYear(), flexibleDate.getMonth());
        }

        return String.format("%04d-%02d-%02d",
            flexibleDate.getYear(),
            flexibleDate.getMonth(),
            flexibleDate.getDay()
        );
    }

    public static Integer getYearNumber(FlexibleDate flexibleDate) {
        if (Objects.isNull(flexibleDate) || Objects.isNull(flexibleDate.getYear()) ||
            flexibleDate.getYear() <= 0) {
            return -1;
        }

        return flexibleDate.getYear();
    }

    public static FlexibleDate now() {
        var today = LocalDate.now();
        return new FlexibleDate(today.getYear(), today.getMonthValue(), today.getDayOfMonth());
    }

    // A partial date resolves to the start of the period that it names.
    @Nullable
    public static LocalDate toLocalDate(FlexibleDate flexibleDate) {
        if (!isDatePresentAndValid(flexibleDate) || hasMalformedComponents(flexibleDate)) {
            return null;
        }

        try {
            return LocalDate.of(
                flexibleDate.getYear(),
                Objects.requireNonNullElse(flexibleDate.getMonth(), 1),
                Objects.requireNonNullElse(flexibleDate.getDay(), 1)
            );
        } catch (DateTimeException e) {
            // A day the month does not have, such as 30 February.
            return null;
        }
    }

    @Nullable
    public static LocalDate toLocalDateEnd(FlexibleDate flexibleDate) {
        if (!isDatePresentAndValid(flexibleDate) || hasMalformedComponents(flexibleDate)) {
            return null;
        }

        try {
            if (Objects.isNull(flexibleDate.getMonth())) {
                return LocalDate.of(flexibleDate.getYear(), 12, 31);
            }

            var yearMonth = YearMonth.of(flexibleDate.getYear(), flexibleDate.getMonth());
            if (Objects.isNull(flexibleDate.getDay())) {
                return yearMonth.atEndOfMonth();
            }

            return yearMonth.atDay(flexibleDate.getDay());
        } catch (DateTimeException e) {
            return null;
        }
    }

    @Nullable
    public static FlexibleDate copyOf(@Nullable FlexibleDate flexibleDate) {
        return Objects.isNull(flexibleDate) ? null :
            new FlexibleDate(flexibleDate.getYear(), flexibleDate.getMonth(),
                flexibleDate.getDay(), flexibleDate.getText());
    }

    @Nullable
    public static FlexibleDate validCopyOf(@Nullable FlexibleDate flexibleDate) {
        if (Objects.isNull(toLocalDate(flexibleDate))) {
            return null;
        }

        return new FlexibleDate(flexibleDate.getYear(), flexibleDate.getMonth(),
            flexibleDate.getDay());
    }

    public static boolean endsAfter(@Nullable FlexibleDate to, LocalDate day) {
        var end = toLocalDateEnd(to);
        return Objects.isNull(end) || end.isAfter(day);
    }

    public static boolean endsBefore(@Nullable FlexibleDate to, LocalDate day) {
        var end = toLocalDateEnd(to);
        return Objects.nonNull(end) && end.isBefore(day);
    }

    @Nullable
    public static FlexibleDate of(@Nullable LocalDate localDate) {
        return Objects.isNull(localDate) ? null : new FlexibleDate(localDate);
    }

    public static boolean isFullDate(@Nullable FlexibleDate flexibleDate) {
        return Objects.nonNull(flexibleDate) && Objects.nonNull(flexibleDate.getYear()) &&
            Objects.nonNull(flexibleDate.getMonth()) && flexibleDate.getMonth() > 0 &&
            Objects.nonNull(flexibleDate.getDay()) && flexibleDate.getDay() > 0;
    }

    public static boolean isValidCalendarDate(FlexibleDate flexibleDate) {
        return Objects.nonNull(toLocalDate(flexibleDate));
    }

    public static boolean isRangeOrdered(FlexibleDate from, FlexibleDate to) {
        var start = toLocalDate(from);
        var end = toLocalDateEnd(to);

        if (Objects.isNull(start) || Objects.isNull(end)) {
            return true;
        }

        return !start.isAfter(end);
    }

    public static boolean isActiveOn(FlexibleDate from, FlexibleDate to, LocalDate day) {
        var start = toLocalDate(from);
        var end = toLocalDateEnd(to);

        return (Objects.isNull(start) || !start.isAfter(day)) &&
            (Objects.isNull(end) || !end.isBefore(day));
    }

    public static boolean coversWholeYear(LocalDate start, LocalDate end) {
        return Objects.nonNull(start) && Objects.nonNull(end) &&
            start.getYear() == end.getYear() && start.getDayOfYear() == 1 &&
            end.equals(LocalDate.of(end.getYear(), 12, 31));
    }

    public static FlexibleDate[] fromPeriod(LocalDate start, LocalDate end) {
        if (coversWholeYear(start, end)) {
            return new FlexibleDate[] {new FlexibleDate(start.getYear()),
                new FlexibleDate(end.getYear())};
        }

        return new FlexibleDate[] {of(start), of(end)};
    }

    public static int compareByStart(FlexibleDate first, FlexibleDate second) {
        return Comparator.nullsLast(Comparator.<LocalDate>naturalOrder())
            .compare(toLocalDate(first), toLocalDate(second));
    }
}
