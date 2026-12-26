package io.github.preludium28.tacet.test;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import java.util.List;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.slf4j.ILoggerFactory;
import org.slf4j.LoggerFactory;

/** Listens to Logback while a test runs, then fails the test if a PESEL was logged. */
class NoPeselInLogsExtension implements BeforeEachCallback, AfterEachCallback {

    private static final Namespace NAMESPACE = Namespace.create(NoPeselInLogsExtension.class);

    @Override
    public void beforeEach(ExtensionContext context) {
        LoggerContext logback = logback();
        PeselDetector detector = new PeselDetector();
        detector.setContext(logback);
        detector.start();
        entryPoints(logback).forEach(logger -> logger.addAppender(detector));
        context.getStore(NAMESPACE).put(PeselDetector.class, detector);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        PeselDetector detector = context.getStore(NAMESPACE).remove(PeselDetector.class, PeselDetector.class);
        List<Logger> loggers = entryPoints(logback());
        boolean sawEverything = loggers.stream().allMatch(logger -> logger.isAttached(detector));
        loggers.forEach(logger -> logger.detachAppender(detector));
        detector.stop();

        List<String> leaks = detector.leaks();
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

    /** Every log entry reaches the root logger or a logger with additivity turned off. */
    private static List<Logger> entryPoints(LoggerContext logback) {
        return logback.getLoggerList().stream()
                .filter(logger -> logger.getName().equals(Logger.ROOT_LOGGER_NAME) || !logger.isAdditive())
                .toList();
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
