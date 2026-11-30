package com.fsd.approvalworkflow.common.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.ElementType.TYPE_USE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Custom constraint: the String must be the name of one of the enum's constants.
 *
 * <pre>
 *   &#64;ValueOfEnum(enumClass = Priority.class)
 *   String priority;     // "HIGH" ok, "high" or "URGENT" -> "must be one of LOW, MEDIUM, HIGH, CRITICAL"
 * </pre>
 *
 * Why not declare the field as the enum type? Jackson would then reject a bad value
 * while reading the JSON, before validation runs, and the client would get a vague
 * "malformed request" instead of a clear message on the right field.
 * Null passes this check on purpose: combine with &#64;NotBlank when the value is required.
 *
 * TYPE_USE lets it validate each element of a list: {@code List<@ValueOfEnum(enumClass = RequestStatus.class) String>}.
 */
@Documented
@Constraint(validatedBy = ValueOfEnumValidator.class)
@Target({FIELD, PARAMETER, TYPE_USE})
@Retention(RUNTIME)
public @interface ValueOfEnum {

    Class<? extends Enum<?>> enumClass();

    /** Leave empty to get "must be one of A, B, C" automatically. */
    String message() default "";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
