package rs.teslaris.core.annotation.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Objects;
import rs.teslaris.core.annotation.ValidFlexibleDate;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;

public class FlexibleDateValidator
    implements ConstraintValidator<ValidFlexibleDate, FlexibleDateDTO> {

    @Override
    public boolean isValid(FlexibleDateDTO value, ConstraintValidatorContext context) {
        if (Objects.isNull(value) || Objects.isNull(value.year()) || value.year() <= 0) {
            return true;
        }

        if (Objects.nonNull(value.month()) && (value.month() < 1 || value.month() > 12)) {
            return true;
        }

        if (Objects.nonNull(value.day()) && value.day() < 1) {
            return true;
        }

        return FlexibleDate.isValidCalendarDate(
            new FlexibleDate(value.year(), value.month(), value.day()));
    }
}
