package ie.dbs.medicare.security;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface StaffOnly {
    StaffRole[] value() default {};
    boolean anonymous() default false;
}
