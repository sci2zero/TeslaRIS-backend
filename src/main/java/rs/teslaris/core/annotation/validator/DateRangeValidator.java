package rs.teslaris.core.annotation.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Objects;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.util.ReflectionUtils;
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;

public class DateRangeValidator implements ConstraintValidator<ValidDateRange, Object> {

    private String from;

    private String to;

    private String message;


    @Override
    public void initialize(ValidDateRange constraint) {
        from = constraint.from();
        to = constraint.to();
        message = constraint.message();
    }

    @Override
    public boolean isValid(Object value, ConstraintValidatorContext context) {
        if (Objects.isNull(value)) {
            return true;
        }

        var valid = FlexibleDate.isRangeOrdered(
            toFlexibleDate(readProperty(value, from)),
            toFlexibleDate(readProperty(value, to)));

        if (!valid) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(message)
                .addPropertyNode(to)
                .addConstraintViolation();
        }

        return valid;
    }

    private Object readProperty(Object target, String property) {
        var wrapper = new BeanWrapperImpl(target);
        if (wrapper.isReadableProperty(property)) {
            return wrapper.getPropertyValue(property);
        }

        try {
            var accessor = target.getClass().getMethod(property);
            ReflectionUtils.makeAccessible(accessor);
            return accessor.invoke(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                "Property " + property + " cannot be read from " + target.getClass().getName(), e);
        }
    }

    private FlexibleDate toFlexibleDate(Object value) {
        if (value instanceof FlexibleDateDTO dto) {
            return FlexibleDateConverter.fromDTONullable(dto);
        }

        if (Objects.isNull(value) || value instanceof FlexibleDate) {
            return (FlexibleDate) value;
        }

        throw new IllegalStateException(
            "Date range bounds must be flexible dates, found " + value.getClass().getName());
    }
}
