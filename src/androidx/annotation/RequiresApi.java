package androidx.annotation;
import java.lang.annotation.*;
/** Compile-time stub (CLASS retention, like the real androidx.annotation). Not shipped in dex. */
@Documented @Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD, ElementType.PACKAGE})
public @interface RequiresApi {
    int value() default 1;
    int api() default 1;
}
