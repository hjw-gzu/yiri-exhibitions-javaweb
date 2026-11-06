package cn.yiricezhan.validation;

import jakarta.validation.*;

import java.nio.charset.StandardCharsets;

public class Utf8PasswordValidator implements ConstraintValidator<Utf8Password, String> {
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return value != null
                && value.length() >= 8
                && value.length() <= 64
                && value.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
