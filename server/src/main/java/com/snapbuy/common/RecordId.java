package com.snapbuy.common;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Pattern;
import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = {})
@Pattern(regexp = "[1-9][0-9]{0,18}")
@Max(Long.MAX_VALUE)
public @interface RecordId {
    String message() default "记录编号无效";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
