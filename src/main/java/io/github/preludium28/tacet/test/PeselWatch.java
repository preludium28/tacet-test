package io.github.preludium28.tacet.test;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import java.io.PrintStream;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Watches Logback, System.out and System.err, and collects every PESEL found, already masked. */
class PeselWatch {

    private final List<String> leaks = new CopyOnWriteArrayList<>();
    private final PeselDetector detector = new PeselDetector(leaks);
    private final LoggerContext logback;
    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;
    private final PrintStream watchedOut = new PeselDetectingStream("System.out", originalOut, leaks);
    private final PrintStream watchedErr = new PeselDetectingStream("System.err", originalErr, leaks);

    PeselWatch(LoggerContext logback) {
        this.logback = logback;
        detector.setContext(logback);
        detector.start();
        System.setOut(watchedOut);
        System.setErr(watchedErr);
        attachToLogback();
    }

    /** Safe to call again: Logback ignores an appender that is already attached. */
    void attachToLogback() {
        entryPoints().forEach(logger -> logger.addAppender(detector));
    }

    boolean isAttachedToLogback() {
        return entryPoints().stream().allMatch(logger -> logger.isAttached(detector));
    }

    List<String> stop() {
        entryPoints().forEach(logger -> logger.detachAppender(detector));
        detector.stop();
        // Someone else may have replaced the stream in the meantime. Then it is theirs to restore.
        if (System.out == watchedOut) {
            System.setOut(originalOut);
        }
        if (System.err == watchedErr) {
            System.setErr(originalErr);
        }
        return leaks;
    }

    /** Every log entry reaches the root logger or a logger with additivity turned off. */
    private List<Logger> entryPoints() {
        return logback.getLoggerList().stream()
                .filter(logger -> logger.getName().equals(Logger.ROOT_LOGGER_NAME) || !logger.isAdditive())
                .toList();
    }
}
