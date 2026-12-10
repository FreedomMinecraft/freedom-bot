package ru.freedomminecraft.plugin.api;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.function.LongSupplier;

/** One running Paper server owns this data directory. */
public final class LoginAttemptOrder implements LongSupplier {
    // Above the epoch-microsecond orders used by previous releases.
    private static final long FIRST_RANGE = 1L << 62;
    private static final long RANGE_SIZE = 65_536;
    private final Path file;
    private long issued;
    private long reserved;

    public LoginAttemptOrder(Path file) {
        this.file = file.toAbsolutePath();
    }

    @Override
    public synchronized long getAsLong() {
        if (issued == reserved) {
            try {
                reserveRange();
            } catch (IOException | ArithmeticException | NumberFormatException error) {
                throw new IllegalStateException("Cannot reserve login attempt numbers", error);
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
            previous = FIRST_RANGE;
        }
        if (previous < Math.max(FIRST_RANGE, reserved)) {
            throw new IOException("Invalid login order watermark");
        }
        long limit = Math.addExact(previous, RANGE_SIZE);
        Path temporary = Files.createTempFile(file.getParent(), "login-order-", ".tmp");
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
