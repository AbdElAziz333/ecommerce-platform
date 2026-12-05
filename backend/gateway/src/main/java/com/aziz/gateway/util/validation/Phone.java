package com.aziz.gateway.util.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.ReportAsSingleViolation;
import jakarta.validation.constraints.Pattern;

import java.lang.annotation.*;

@Documented @Constraint(validatedBy = {}) @ReportAsSingleViolation
@Pattern(regexp = "^\\+?[0-9]{11,13}$")
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Phone {
    String message() default "must be 11-13 digits, optional leading +";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}