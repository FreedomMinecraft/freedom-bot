package ru.freedomminecraft.plugin.api;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.function.LongSupplier;

/** Один экземпляр сервера владеет файлом счётчика. */
public final class PersistentRequestOrder implements LongSupplier {
    private static final long LOGIN_INITIAL_ORDER = 1L << 62;
    private static final long RANGE_SIZE = 65_536;
    private final Path file;
    private final long initialOrder;
    private long issued;
    private long reserved;

    public static PersistentRequestOrder forLogin(Path file) {
        return new PersistentRequestOrder(file, LOGIN_INITIAL_ORDER);
    }

    public PersistentRequestOrder(Path file, long initialOrder) {
        this.file = file.toAbsolutePath();
        this.initialOrder = initialOrder;
    }

    @Override
    public synchronized long getAsLong() {
        if (issued == reserved) {
            try {
                reserveRange();
            } catch (IOException | ArithmeticException | NumberFormatException error) {
                throw new IllegalStateException("Не удалось зарезервировать номера в " + file, error);
            }
        }
        return ++issued;
    }

    private void reserveRange() throws IOException {
        long previous;
        try {
            previous = Long.parseLong(Files.readString(file).strip());
        } catch (NoSuchFileException missing) {
            if (reserved != 0) {
                throw missing;
            }
            previous = initialOrder;
        }
        if (previous < Math.max(initialOrder, reserved)) {
            throw new IOException("Некорректная верхняя граница счетчика");
        }

        long limit =  Math.addExact(previous, RANGE_SIZE);
        Path temporary = Files.createTempFile(file.getParent(), "request-order-", ".tmp");
        try {
            Files.writeString(temporary, Long.toString(limit), StandardOpenOption.WRITE, StandardOpenOption.SYNC);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
        issued = previous;
        reserved = limit;
    }
}
