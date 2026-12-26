package io.github.preludium28.tacet.test;

import io.github.preludium28.tacet.PeselMasker;
import java.io.PrintStream;
import java.util.List;

/** Passes everything on to the original stream unchanged and reports any PESEL it sees. */
class PeselDetectingStream extends PrintStream {

    private final String name;
    private final PrintStream original;
    private final List<String> leaks;

    PeselDetectingStream(String name, PrintStream original, List<String> leaks) {
        super(original, true);
        this.name = name;
        this.original = original;
        this.leaks = leaks;
    }

    // The other print, println and printf methods end up in one of the methods below.

    @Override
    public void print(String text) {
        check(text);
        original.print(text);
    }

    @Override
    public void print(Object object) {
        print(String.valueOf(object));
    }

    @Override
    public void print(char[] text) {
        print(new String(text));
    }

    @Override
    public void print(char character) {
        original.print(character);
    }

    @Override
    public void print(long number) {
        print(String.valueOf(number));
    }

    @Override
    public void write(byte[] bytes, int offset, int length) {
        check(new String(bytes, offset, length));
        original.write(bytes, offset, length);
    }

    private void check(String text) {
        if (!PeselDetector.hasPesel(text)) {
            return;
        }
        List<StackWalker.StackFrame> stack = StackWalker.getInstance().walk(frames -> frames.toList());
        // Log entries printed to the console are already checked by PeselDetector.
        if (stack.stream().anyMatch(frame -> frame.getClassName().startsWith("ch.qos.logback."))) {
            return;
        }
        String caller = stack.stream()
                .filter(frame -> !frame.getClassName().startsWith("java."))
                .filter(frame -> !frame.getClassName().equals(PeselDetectingStream.class.getName()))
                .findFirst()
                .map(frame -> " " + frame.getClassName() + " (" + frame.getFileName() + ":" + frame.getLineNumber() + ")")
                .orElse("");
        leaks.add(PeselMasker.mask(name + caller + ": " + text.strip()));
    }
}
