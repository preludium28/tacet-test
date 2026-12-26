package io.github.preludium28.tacet.test;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import io.github.preludium28.tacet.PeselMasker;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Remembers log entries that contain a PESEL. Keeps only masked text, never the number itself. */
class PeselDetector extends AppenderBase<ILoggingEvent> {

    private final List<String> leaks = new CopyOnWriteArrayList<>();

    @Override
    protected void append(ILoggingEvent event) {
        List<String> places = new ArrayList<>();
        if (hasPesel(event.getFormattedMessage())) {
            places.add("message");
        }
        if (event.getThrowableProxy() != null && hasPesel(ThrowableProxyUtil.asString(event.getThrowableProxy()))) {
            places.add("exception");
        }
        event.getMDCPropertyMap().forEach((key, value) -> {
            if (hasPesel(key) || hasPesel(value)) {
                places.add("MDC \"" + key + "\"");
            }
        });
        if (event.getKeyValuePairs() != null) {
            event.getKeyValuePairs().forEach(pair -> {
                if (hasPesel(pair.key) || hasPesel(String.valueOf(pair.value))) {
                    places.add("key-value \"" + pair.key + "\"");
                }
            });
        }
        if (!places.isEmpty()) {
            leaks.add(PeselMasker.mask(describe(event, places)));
        }
    }

    List<String> leaks() {
        return leaks;
    }

    private static String describe(ILoggingEvent event, List<String> places) {
        StackTraceElement[] caller = event.getCallerData();
        String location = caller.length == 0 ? "" : " (" + caller[0].getFileName() + ":" + caller[0].getLineNumber() + ")";
        return event.getLevel() + " " + event.getLoggerName() + location
                + ", in " + String.join(", ", places) + ": " + event.getFormattedMessage();
    }

    private static boolean hasPesel(String text) {
        return text != null && !PeselMasker.mask(text).equals(text);
    }
}
