package io.github.preludium28.tacet.test;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

/**
 * Fails a test when the code it runs writes a PESEL number (Polish national ID) to Logback,
 * {@code System.out} or {@code System.err}.
 * Put it on a test class, a base class or a single test method.
 *
 * <p>With parallel tests turned on, an annotated test runs alone, because logs are shared by all tests.
 */
@Documented
@Inherited
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@ResourceLock(Resources.GLOBAL)
@ExtendWith(NoPeselInLogsExtension.class)
public @interface NoPeselInLogs {
}
