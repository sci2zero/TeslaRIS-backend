package rs.teslaris.core.annotation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import rs.teslaris.core.annotation.validator.FlexibleDateValidator;

@Documented
@Constraint(validatedBy = FlexibleDateValidator.class)
@Target({ElementType.TYPE, ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidFlexibleDate {

    String message() default "Date is not a valid calendar date.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
