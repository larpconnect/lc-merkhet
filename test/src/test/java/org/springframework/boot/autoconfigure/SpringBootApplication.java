package org.springframework.boot.autoconfigure;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Test-only stub mirroring Spring Boot's {@code @SpringBootApplication} scan attributes. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface SpringBootApplication {

  String[] scanBasePackages() default {};

  Class<?>[] scanBasePackageClasses() default {};
}
