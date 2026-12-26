package io.github.preludium28.tacet.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.DiscoverySelector;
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
    void failsOnPrintln() {
        String error = assertFails("println");
        assertTrue(error.contains("System.out " + Samples.class.getName() + " (NoPeselInLogsTest.java:"), error);
        assertTrue(error.contains("): Customer [PESEL]"), error);
    }

    @Test
    void failsOnPrintf() {
        assertTrue(assertFails("printf").contains("System.out"));
    }

    @Test
    void failsOnPrintedNumber() {
        assertTrue(assertFails("printlnLong").contains("System.out"));
    }

    @Test
    void failsOnPrintStackTrace() {
        String error = assertFails("printStackTrace");
        assertTrue(error.contains("System.err " + Samples.class.getName()), error);
    }

    @Test
    void reportsConsoleLogEntryOnce() {
        ConsoleAppender<ILoggingEvent> console = new ConsoleAppender<>();
        PatternLayoutEncoder encoder = new PatternLayoutEncoder();
        encoder.setContext(logback());
        encoder.setPattern("%msg%n");
        encoder.start();
        console.setContext(logback());
        console.setEncoder(encoder);
        console.start();
        logback().getLogger(Logger.ROOT_LOGGER_NAME).addAppender(console);
        assertFalse(assertFails("message").contains("System.out"));
    }

    @Test
    void firstTestReportsLeakFromBeforeAll() {
        TestExecutionSummary summary = run(selectClass(BeforeAllSamples.class));
        assertEquals(2, summary.getTestsStartedCount());
        assertEquals(1, summary.getTestsFailedCount());
    }

    @Test
    void toleratesLoggingResetBetweenBeforeAllAndTest() {
        TestExecutionSummary summary = run(selectClass(ResetBeforeTestSamples.class));
        assertEquals(1, summary.getTestsSucceededCount());
    }

    @Test
    void reportsNestedLeakOnce() {
        TestExecutionSummary summary = run(selectClass(NestedSamples.class));
        assertEquals(2, summary.getTestsStartedCount());
        assertEquals(1, summary.getTotalFailureCount());
    }

    @Test
    void parallelTestsDoNotAffectEachOther() {
        LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selectClass(ParallelCleanSamples.class), selectClass(ParallelLeakingSamples.class))
                .configurationParameter("junit.jupiter.execution.parallel.enabled", "true")
                .configurationParameter("junit.jupiter.execution.parallel.mode.default", "concurrent")
                .configurationParameter("junit.jupiter.execution.parallel.config.strategy", "fixed")
                .configurationParameter("junit.jupiter.execution.parallel.config.fixed.parallelism", "4")
                .build();
        ParallelLeakingSamples.MOST_AT_ONCE.set(0);
        TestExecutionSummary summary = run(request);
        assertEquals(40, summary.getTestsSucceededCount(), () -> summary.getFailures().toString());
        assertTrue(ParallelLeakingSamples.MOST_AT_ONCE.get() > 1, "samples did not run in parallel");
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
        PrintStream out = System.out;
        PrintStream err = System.err;
        run(Samples.class, "message");
        assertSame(out, System.out);
        assertSame(err, System.err);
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
        TestExecutionSummary summary = run(selectMethod(samples, method));
        assertEquals(1, summary.getTestsStartedCount());
        return summary;
    }

    private static TestExecutionSummary run(DiscoverySelector selector) {
        return run(LauncherDiscoveryRequestBuilder.request().selectors(selector).build());
    }

    private static TestExecutionSummary run(LauncherDiscoveryRequest request) {
        SummaryGeneratingListener listener = new SummaryGeneratingListener();
        LauncherFactory.create().execute(request, listener);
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
        void println() {
            System.out.println("Customer " + PESEL);
        }

        @Test
        void printf() {
            System.out.printf("Customer %s%n", PESEL);
        }

        @Test
        void printlnLong() {
            System.out.println(Long.parseLong(PESEL));
        }

        @Test
        void printStackTrace() {
            new IllegalStateException("Customer " + PESEL).printStackTrace();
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

    @NoPeselInLogs
    static class BeforeAllSamples {

        @BeforeAll
        static void setUpAll() {
            LOG.info("Customer {}", PESEL);
        }

        @RepeatedTest(2)
        void clean() {
        }
    }

    @NoPeselInLogs
    static class ResetBeforeTestSamples {

        ResetBeforeTestSamples() {
            logback().reset();
        }

        @Test
        void clean() {
        }
    }

    @NoPeselInLogs
    static class NestedSamples {

        @Test
        void clean() {
        }

        @Nested
        class Inner {

            @Test
            void leaking() {
                LOG.info("Customer {}", PESEL);
            }
        }
    }

    @NoPeselInLogs
    static class ParallelCleanSamples {

        @RepeatedTest(20)
        void clean() throws InterruptedException {
            Thread.sleep(5);
        }
    }

    /** Not annotated, so it may log a PESEL, but it must not fail the annotated tests. */
    static class ParallelLeakingSamples {

        static final AtomicInteger MOST_AT_ONCE = new AtomicInteger();
        private static final AtomicInteger RUNNING = new AtomicInteger();

        @RepeatedTest(20)
        void leaking() throws InterruptedException {
            MOST_AT_ONCE.accumulateAndGet(RUNNING.incrementAndGet(), Math::max);
            LOG.info("Customer {}", PESEL);
            Thread.sleep(5);
            RUNNING.decrementAndGet();
        }
    }
}
