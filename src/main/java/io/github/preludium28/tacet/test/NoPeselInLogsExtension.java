package io.github.preludium28.tacet.test;

import ch.qos.logback.classic.LoggerContext;
import java.util.List;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.Store;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;

/** Watches logs and the console while a test runs, then fails the test if a PESEL appeared there. */
class NoPeselInLogsExtension
        implements BeforeAllCallback, BeforeEachCallback, AfterEachCallback, AfterAllCallback {

    private static final Namespace NAMESPACE = Namespace.create(NoPeselInLogsExtension.class);

    /** Starts early to cover {@code @BeforeAll} methods. The first test reports what they leaked. */
    @Override
    public void beforeAll(ExtensionContext context) {
        startOrContinue(context);
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        startOrContinue(context);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        finish(context);
    }

    /** Only has something to do if no test ran after {@code @BeforeAll}. */
    @Override
    public void afterAll(ExtensionContext context) {
        finish(context);
    }

    private static void startOrContinue(ExtensionContext context) {
        PeselWatch watch = store(context).get(PeselWatch.class, PeselWatch.class);
        if (watch == null) {
            store(context).put(PeselWatch.class, new PeselWatch(logback()));
        } else {
            // Spring Boot resets Logback when it starts, which may happen after beforeAll.
            watch.attachToLogback();
        }
    }

    private static void finish(ExtensionContext context) {
        PeselWatch watch = store(context).remove(PeselWatch.class, PeselWatch.class);
        if (watch == null) {
            return;
        }
        boolean sawEverything = watch.isAttachedToLogback();
        List<String> leaks = watch.stop();
        if (!leaks.isEmpty()) {
            throw new AssertionError("PESEL found in logs. The number is hidden here as [PESEL].\n  "
                    + String.join("\n  ", leaks));
        }
        // A silent pass would be misleading: some entries may have gone unchecked.
        if (!sawEverything) {
            throw new AssertionError("Cannot tell whether a PESEL was logged: "
                    + "the Logback configuration changed while the test was running.");
        }
    }

    /** One store for the whole run, because Logback and System.out are shared by all tests too. */
    private static Store store(ExtensionContext context) {
        return context.getRoot().getStore(NAMESPACE);
    }

    private static LoggerContext logback() {
        ILoggerFactory factory = LoggerFactory.getILoggerFactory();
        if (factory instanceof LoggerContext logback) {
            return logback;
        }
        throw new IllegalStateException("@NoPeselInLogs needs Logback, but SLF4J uses "
                + factory.getClass().getName());
    }
}
