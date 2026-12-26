package io.github.preludium28.tacet.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.junit.platform.launcher.listeners.TestExecutionSummary;
import org.junit.platform.launcher.listeners.TestExecutionSummary.Failure;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/** Runs small sample tests through JUnit and checks which of them fail, and why. */
class NoPeselInLogsTest {

    private static final String PESEL = "44051401359";
    private static final Logger LOG = LoggerFactory.getLogger("app.Payments");
    private static final Logger AUDIT = LoggerFactory.getLogger("app.Audit");

    @BeforeEach
    void setUp() {
        logback().getLogger(Logger.ROOT_LOGGER_NAME).setLevel(Level.INFO);
        logback().getLogger("app.Audit").setAdditive(false);
    }

    @AfterEach
    void tearDown() {
        logback().reset();
    }

    @Test
    void passesWhenLogsAreClean() {
        assertPasses("clean");
    }

    @Test
    void ignoresDisabledLevels() {
        assertPasses("debugIsOff");
    }

    @Test
    void failsOnMessageAndPointsToTheLine() {
        String error = assertFails("message");
        assertTrue(error.contains("INFO app.Payments (NoPeselInLogsTest.java:"), error);
        assertTrue(error.contains("in message: Payment failed for customer [PESEL]"), error);
    }

    @Test
    void failsOnExceptionCause() {
        assertTrue(assertFails("exceptionCause").contains("in exception: Payment failed"));
    }

    @Test
    void failsOnMdc() {
        assertTrue(assertFails("mdc").contains("in MDC \"user\": Hello"));
    }

    @Test
    void failsOnKeyValue() {
        assertTrue(assertFails("keyValue").contains("in key-value \"user\": Hello"));
    }

    @Test
    void failsOnNonAdditiveLogger() {
        assertTrue(assertFails("nonAdditive").contains("app.Audit"));
    }

    @Test
    void failsOnOtherThread() {
        assertFails("otherThread");
    }

    @Test
    void failsWhenLoggingIsReconfigured() {
        assertTrue(assertFails("reconfigured").contains("configuration changed"));
    }

    @Test
    void keepsTheOriginalFailure() {
        TestExecutionSummary summary = run(Samples.class, "failsOnItsOwn");
        Throwable error = summary.getFailures().get(0).getException();
        assertEquals("original", error.getMessage());
        assertEquals(1, error.getSuppressed().length);
    }

    @Test
    void worksOnSingleMethod() {
        assertEquals(1, run(MethodSamples.class, "annotated").getTestsFailedCount());
        assertEquals(0, run(MethodSamples.class, "notAnnotated").getTestsFailedCount());
    }

    @Test
    void worksOnBaseClass() {
        assertEquals(1, run(InheritedSamples.class, "message").getTestsFailedCount());
    }

    @Test
    void leavesNothingBehind() {
        run(Samples.class, "message");
        assertFalse(logback().getLogger(Logger.ROOT_LOGGER_NAME).iteratorForAppenders().hasNext());
        assertFalse(logback().getLogger("app.Audit").iteratorForAppenders().hasNext());
        assertPasses("clean");
    }

    private static void assertPasses(String method) {
        TestExecutionSummary summary = run(Samples.class, method);
        assertEquals(1, summary.getTestsSucceededCount(), () -> summary.getFailures().toString());
    }

    /** Returns the error message, after checking that it does not repeat the PESEL. */
    private static String assertFails(String method) {
        List<Failure> failures = run(Samples.class, method).getFailures();
        assertEquals(1, failures.size());
        String error = failures.get(0).getException().getMessage();
        assertFalse(error.contains(PESEL), error);
        return error;
    }

    private static TestExecutionSummary run(Class<?> samples, String method) {
        LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selectMethod(samples, method))
                .build();
        SummaryGeneratingListener listener = new SummaryGeneratingListener();
        LauncherFactory.create().execute(request, listener);
        assertEquals(1, listener.getSummary().getTestsStartedCount());
        return listener.getSummary();
    }

    private static LoggerContext logback() {
        return (LoggerContext) LoggerFactory.getILoggerFactory();
    }

    @NoPeselInLogs
    static class Samples {

        @Test
        void clean() {
            LOG.info("Payment failed for customer {}", 17);
        }

        @Test
        void debugIsOff() {
            LOG.debug("Customer {}", PESEL);
        }

        @Test
        void message() {
            LOG.info("Payment failed for customer {}", PESEL);
        }

        @Test
        void exceptionCause() {
            LOG.error("Payment failed", new IllegalStateException("outer", new RuntimeException(PESEL)));
        }

        @Test
        void mdc() {
            try (MDC.MDCCloseable ignored = MDC.putCloseable("user", PESEL)) {
                LOG.info("Hello");
            }
        }

        @Test
        void keyValue() {
            LOG.atInfo().addKeyValue("user", PESEL).log("Hello");
        }

        @Test
        void nonAdditive() {
            AUDIT.info("Customer {}", PESEL);
        }

        @Test
        void otherThread() throws InterruptedException {
            Thread thread = new Thread(() -> LOG.info("Customer {}", PESEL));
            thread.start();
            thread.join();
        }

        @Test
        void reconfigured() {
            logback().reset();
            LOG.info("Customer {}", PESEL);
        }

        @Test
        void failsOnItsOwn() {
            LOG.info("Customer {}", PESEL);
            throw new IllegalStateException("original");
        }
    }

    static class MethodSamples {

        @Test
        @NoPeselInLogs
        void annotated() {
            LOG.info("Customer {}", PESEL);
        }

        @Test
        void notAnnotated() {
            LOG.info("Customer {}", PESEL);
        }
    }

    static class InheritedSamples extends Samples {
    }
}
