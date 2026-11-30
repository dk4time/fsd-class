package com.fsd.approvalworkflow.common.validation;

import java.util.Arrays;
import java.util.List;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValueOfEnumValidator implements ConstraintValidator<ValueOfEnum, CharSequence> {

    private List<String> allowed;
    private String message;

    @Override
    public void initialize(ValueOfEnum annotation) {
        allowed = Arrays.stream(annotation.enumClass().getEnumConstants()).map(Enum::name).toList();
        message = annotation.message().isBlank()
                ? "must be one of " + String.join(", ", allowed)
                : annotation.message();
    }

    @Override
    public boolean isValid(CharSequence value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // @NotBlank decides whether the value is required
        }
        if (allowed.contains(value.toString())) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}
