package cn.yiricezhan.validation;

import jakarta.validation.*;

import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = Utf8PasswordValidator.class)
public @interface Utf8Password {
    String message() default "密码需8至64字符且UTF-8长度不超过72字节";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
