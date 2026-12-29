package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.ValidationException;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;

class FlexibleDateValidationTest {

    private static ValidatorFactory validatorFactory;

    private static Validator validator;


    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    private static Set<String> messages(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
            .map(ConstraintViolation::getMessage)
            .collect(Collectors.toSet());
    }

    private static Set<String> paths(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
            .map(violation -> violation.getPropertyPath().toString())
            .collect(Collectors.toSet());
    }

    @ParameterizedTest
    @CsvSource(value = {
        "2020, null, null",
        "2020, 2, null",
        "2020, 2, 29",
        "2021, 12, 31"
    }, nullValues = "null")
    void shouldAcceptValidDate(Integer year, Integer month, Integer day) {
        assertTrue(validator.validate(new FlexibleDateDTO(year, month, day, null)).isEmpty());
    }

    @ParameterizedTest
    @CsvSource(value = {
        "2021, 2, 29",
        "2020, 4, 31",
        "2020, 1, 32",
        "2020, null, 5"
    }, nullValues = "null")
    void shouldRejectDateThatDoesNotExist(Integer year, Integer month, Integer day) {
        var violations = validator.validate(new FlexibleDateDTO(year, month, day, null));

        assertEquals(Set.of("Date is not a valid calendar date."), messages(violations));
    }

    @Test
    void shouldReportOnlyMonthBoundWhenMonthIsTooLarge() {
        var violations = validator.validate(new FlexibleDateDTO(2020, 13, 1, null));

        assertEquals(Set.of("Month must not be greater than 12."), messages(violations));
    }

    @Test
    void shouldReportOnlyMissingYearWhenYearIsAbsent() {
        var violations = validator.validate(new FlexibleDateDTO(null, 2, 30, null));

        assertEquals(Set.of("Year must be present."), messages(violations));
    }

    @Test
    void shouldRejectFreeTextDate() {
        var violations = validator.validate(new FlexibleDateDTO(2020, null, null, "spring 2020"));

        assertEquals(Set.of("Free text dates are not supported."), messages(violations));
    }

    @Test
    void shouldAcceptOrderedPartialRange() {
        var range = new RecordRange(new FlexibleDateDTO(2020, null, null, null),
            new FlexibleDateDTO(2020, 3, null, null));

        assertTrue(validator.validate(range).isEmpty());
    }

    @Test
    void shouldAcceptOpenRange() {
        assertTrue(validator.validate(
            new RecordRange(new FlexibleDateDTO(2020, null, null, null), null)).isEmpty());
        assertTrue(validator.validate(
            new RecordRange(null, new FlexibleDateDTO(2020, null, null, null))).isEmpty());
    }

    @Test
    void shouldRejectReversedRangeOnEndDate() {
        var range = new RecordRange(new FlexibleDateDTO(2020, 7, null, null),
            new FlexibleDateDTO(2020, 6, null, null));

        var violations = validator.validate(range);

        assertEquals(Set.of("Start date must not be after end date."), messages(violations));
        assertEquals(Set.of("dateTo"), paths(violations));
    }

    @Test
    void shouldReadRangeBoundsThroughGetters() {
        var range = new BeanRange(new FlexibleDateDTO(2021, null, null, null),
            new FlexibleDateDTO(2020, null, null, null));

        assertEquals(Set.of("dateTo"), paths(validator.validate(range)));
    }

    @Test
    void shouldValidateEachDeclaredRange() {
        var range = new MultipleRanges(
            new FlexibleDateDTO(2021, null, null, null),
            new FlexibleDateDTO(2020, null, null, null),
            new FlexibleDateDTO(2019, null, null, null),
            new FlexibleDateDTO(2018, null, null, null));

        assertEquals(Set.of("dateTo", "reviewDateTo"), paths(validator.validate(range)));
    }

    @Test
    void shouldReportOnlyInvalidDateWhenRangeBoundDoesNotExist() {
        var range = new RecordRange(new FlexibleDateDTO(2021, 2, 30, null),
            new FlexibleDateDTO(2020, null, null, null));

        var violations = validator.validate(range);

        assertEquals(Set.of("Date is not a valid calendar date."), messages(violations));
        assertEquals(Set.of("dateFrom"), paths(violations));
    }

    @Test
    void shouldFailForNonDateRangeBounds() {
        assertThrows(ValidationException.class,
            () -> validator.validate(new WrongTypeRange("2020", "2021")));
    }

    @ValidDateRange(from = "dateFrom", to = "dateTo")
    private record RecordRange(@Valid FlexibleDateDTO dateFrom, @Valid FlexibleDateDTO dateTo) {
    }

    @ValidDateRange(from = "dateFrom", to = "dateTo")
    @Getter
    @AllArgsConstructor
    private static class BeanRange {

        private FlexibleDateDTO dateFrom;

        private FlexibleDateDTO dateTo;
    }

    @ValidDateRange(from = "dateFrom", to = "dateTo")
    @ValidDateRange(from = "reviewDateFrom", to = "reviewDateTo")
    private record MultipleRanges(FlexibleDateDTO dateFrom, FlexibleDateDTO dateTo,
                                  FlexibleDateDTO reviewDateFrom, FlexibleDateDTO reviewDateTo) {
    }

    @ValidDateRange(from = "dateFrom", to = "dateTo")
    private record WrongTypeRange(String dateFrom, String dateTo) {
    }
}
