package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;

class FlexibleDateTest {

    @ParameterizedTest
    @CsvSource(value = {
        "2020, null, null, 2020-12-31",
        "2020, 2, null, 2020-02-29",
        "2021, 2, null, 2021-02-28",
        "2020, 4, null, 2020-04-30",
        "2020, 4, 15, 2020-04-15"
    }, nullValues = "null")
    void shouldResolvePartialDateToEndOfPeriod(Integer year, Integer month, Integer day,
                                               LocalDate expected) {
        assertEquals(expected, FlexibleDate.toLocalDateEnd(new FlexibleDate(year, month, day)));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "null, null, null",
        "0, null, null",
        "2020, 13, null",
        "2020, 0, null",
        "2020, null, 5",
        "2021, 2, 29",
        "2020, 4, 31"
    }, nullValues = "null")
    void shouldNotResolveEndOfInvalidDate(Integer year, Integer month, Integer day) {
        assertNull(FlexibleDate.toLocalDateEnd(new FlexibleDate(year, month, day)));
    }

    @Test
    void shouldNotResolveEndOfMissingDate() {
        assertNull(FlexibleDate.toLocalDateEnd(null));
    }

    @Test
    void shouldCreateFullDateFromLocalDate() {
        var date = FlexibleDate.of(LocalDate.of(2023, 7, 9));

        assertEquals(2023, date.getYear());
        assertEquals(7, date.getMonth());
        assertEquals(9, date.getDay());
        assertNull(date.getText());
    }

    @Test
    void shouldCreateNoDateFromMissingLocalDate() {
        assertNull(FlexibleDate.of(null));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "2020, null, null, true",
        "2020, 2, null, true",
        "2020, 2, 29, true",
        "2021, 2, 29, false",
        "2020, 4, 31, false",
        "2020, 1, 32, false",
        "2020, 13, null, false",
        "2020, null, 5, false",
        "0, null, null, false",
        "null, 1, 1, false"
    }, nullValues = "null")
    void shouldRecogniseValidCalendarDates(Integer year, Integer month, Integer day,
                                           boolean expected) {
        assertEquals(expected,
            FlexibleDate.isValidCalendarDate(new FlexibleDate(year, month, day)));
    }

    @ParameterizedTest
    @CsvSource(value = {
        "2020, null, null, 2020, 3, null, true",
        "2020, 6, null, 2020, null, null, true",
        "2020, 6, 30, 2020, 6, null, true",
        "2020, 6, 30, 2020, 6, 30, true",
        "2020, 7, null, 2020, 6, null, false",
        "2021, null, null, 2020, null, null, false",
        "2020, 6, 30, 2020, 6, 29, false"
    }, nullValues = "null")
    void shouldCompareRangeByStartOfFromAndEndOfTo(Integer fromYear, Integer fromMonth,
                                                   Integer fromDay, Integer toYear,
                                                   Integer toMonth, Integer toDay,
                                                   boolean expected) {
        assertEquals(expected, FlexibleDate.isRangeOrdered(
            new FlexibleDate(fromYear, fromMonth, fromDay),
            new FlexibleDate(toYear, toMonth, toDay)));
    }

    @Test
    void shouldTreatOpenOrInvalidRangeBoundsAsOrdered() {
        var date = new FlexibleDate(2020);

        assertTrue(FlexibleDate.isRangeOrdered(null, date));
        assertTrue(FlexibleDate.isRangeOrdered(date, null));
        assertTrue(FlexibleDate.isRangeOrdered(new FlexibleDate(2030, 2, 30), date));
    }

    @Test
    void shouldBeActiveThroughWholePartialPeriod() {
        var from = new FlexibleDate(2020);
        var to = new FlexibleDate(2021, 3);

        assertTrue(FlexibleDate.isActiveOn(from, to, LocalDate.of(2020, 1, 1)));
        assertTrue(FlexibleDate.isActiveOn(from, to, LocalDate.of(2021, 3, 31)));
        assertFalse(FlexibleDate.isActiveOn(from, to, LocalDate.of(2019, 12, 31)));
        assertFalse(FlexibleDate.isActiveOn(from, to, LocalDate.of(2021, 4, 1)));
    }

    @Test
    void shouldBeActiveOnAnyDayWhenBoundsAreOpen() {
        var day = LocalDate.of(2020, 5, 5);

        assertTrue(FlexibleDate.isActiveOn(null, null, day));
        assertTrue(FlexibleDate.isActiveOn(new FlexibleDate(2020), null, day));
        assertTrue(FlexibleDate.isActiveOn(null, new FlexibleDate(2020), day));
        assertFalse(FlexibleDate.isActiveOn(null, new FlexibleDate(2019), day));
    }

    @Test
    void shouldCompareByStartOfPeriodWithMissingDatesLast() {
        var year = new FlexibleDate(2020);
        var january = new FlexibleDate(2020, 1, 1);
        var march = new FlexibleDate(2020, 3);

        assertEquals(0, FlexibleDate.compareByStart(year, january));
        assertTrue(FlexibleDate.compareByStart(january, march) < 0);
        assertTrue(FlexibleDate.compareByStart(march, year) > 0);
        assertTrue(FlexibleDate.compareByStart(year, null) < 0);
        assertTrue(FlexibleDate.compareByStart(null, year) > 0);
        assertEquals(0, FlexibleDate.compareByStart(null, null));
    }

    @Test
    void shouldConvertMissingDTOToNullWhenNullable() {
        assertNull(FlexibleDateConverter.fromDTONullable(null));
    }

    @Test
    void shouldConvertPresentDTOWhenNullable() {
        var date = FlexibleDateConverter.fromDTONullable(new FlexibleDateDTO(2020, 5, null, null));

        assertEquals(2020, date.getYear());
        assertEquals(5, date.getMonth());
        assertNull(date.getDay());
    }

    @Test
    void shouldRecogniseWholeYearPeriod() {
        assertTrue(FlexibleDate.coversWholeYear(LocalDate.of(2020, 1, 1),
            LocalDate.of(2020, 12, 31)));
        assertFalse(FlexibleDate.coversWholeYear(LocalDate.of(2020, 1, 1),
            LocalDate.of(2021, 12, 31)));
        assertFalse(FlexibleDate.coversWholeYear(LocalDate.of(2020, 1, 2),
            LocalDate.of(2020, 12, 31)));
        assertFalse(FlexibleDate.coversWholeYear(LocalDate.of(2020, 1, 1),
            null));
    }

    @Test
    void shouldTurnWholeYearPeriodIntoYearOnlyDates() {
        var period = FlexibleDate.fromPeriod(LocalDate.of(2020, 1, 1), LocalDate.of(2020, 12, 31));

        assertEquals(2020, period[0].getYear());
        assertNull(period[0].getMonth());
        assertEquals(2020, period[1].getYear());
        assertNull(period[1].getMonth());
    }

    @Test
    void shouldKeepOtherPeriodsAsFullDates() {
        var period = FlexibleDate.fromPeriod(LocalDate.of(2021, 3, 6), null);

        assertEquals(LocalDate.of(2021, 3, 6), FlexibleDate.toLocalDate(period[0]));
        assertEquals(6, period[0].getDay());
        assertNull(period[1]);
    }

    @Test
    void shouldCompareByValue() {
        assertEquals(new FlexibleDate(2020, 5, 1), new FlexibleDate(2020, 5, 1));
        assertEquals(new FlexibleDate(2020).hashCode(), new FlexibleDate(2020).hashCode());
        assertNotEquals(new FlexibleDate(2020), new FlexibleDate(2020, 1, 1));
    }

    @Test
    void shouldCopyIntoNewInstance() {
        var original = new FlexibleDate(2020, 5);
        var copy = FlexibleDate.copyOf(original);

        assertEquals(original, copy);
        assertNotSame(original, copy);
        assertNull(FlexibleDate.copyOf(null));
    }

    @Test
    void shouldEndAfterDayUntilLastDayOfPeriod() {
        assertTrue(FlexibleDate.endsAfter(null, LocalDate.of(2026, 12, 21)));
        assertTrue(FlexibleDate.endsAfter(new FlexibleDate(2026), LocalDate.of(2026, 12, 30)));
        assertFalse(FlexibleDate.endsAfter(new FlexibleDate(2026), LocalDate.of(2026, 12, 31)));
        assertTrue(FlexibleDate.endsAfter(new FlexibleDate(2024, 2), LocalDate.of(2024, 2, 28)));
        assertFalse(FlexibleDate.endsAfter(new FlexibleDate(2024, 2), LocalDate.of(2024, 2, 29)));
        assertFalse(
            FlexibleDate.endsAfter(new FlexibleDate(2026, 12, 21), LocalDate.of(2026, 12, 21)));
    }

    @Test
    void shouldEndBeforeDayOnlyAfterWholePeriod() {
        assertFalse(FlexibleDate.endsBefore(null, LocalDate.of(2026, 12, 21)));
        assertFalse(FlexibleDate.endsBefore(new FlexibleDate(2025), LocalDate.of(2025, 12, 31)));
        assertTrue(FlexibleDate.endsBefore(new FlexibleDate(2025), LocalDate.of(2026, 1, 1)));
        assertTrue(FlexibleDate.endsBefore(new FlexibleDate(2026, 11), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void shouldCopyOnlyValidDatesWithoutText() {
        var original = new FlexibleDate(2024, 3, null, "spring 2024");

        var copy = FlexibleDate.validCopyOf(original);

        assertEquals(new FlexibleDate(2024, 3), copy);
        assertNotSame(original, copy);
        assertEquals(new FlexibleDate(2024), FlexibleDate.validCopyOf(new FlexibleDate(2024)));
        assertNull(FlexibleDate.validCopyOf(null));
        assertNull(FlexibleDate.validCopyOf(new FlexibleDate(null, 3, 1)));
        assertNull(FlexibleDate.validCopyOf(new FlexibleDate(2024, 0)));
        assertNull(FlexibleDate.validCopyOf(new FlexibleDate(2023, 2, 29)));
    }
}
