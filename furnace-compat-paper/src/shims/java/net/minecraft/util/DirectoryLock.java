package net.minecraft.util;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** 월드 폴더 잠금(Mojang 이름, session.lock): 여는 쪽이 하나가 되게 파일을 잡고 있는다. */
class DirectoryLock implements AutoCloseable {

    private final FileChannel lockFile;
    private final FileLock lock;
    /** 바닐라가 잠금 파일에 적는 표지 글자(눈사람). */
    private static final ByteBuffer DUMMY = ByteBuffer.wrap("\u2603".getBytes(StandardCharsets.UTF_8));

    private DirectoryLock(FileChannel channel, FileLock lock) {
        this.lockFile = channel;
        this.lock = lock;
    }

    /** 폴더를 만들고 잠근다. 다른 프로세스가 쥐고 있으면 LockException, 같은 JVM 이면 OverlappingFileLockException(바닐라와 같다). */
    public static DirectoryLock create(Path path) throws IOException {
        Path file = path.resolve("session.lock");
        Files.createDirectories(Files.exists(path) ? path.toRealPath() : path);
        FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            channel.write(DUMMY.duplicate());
            channel.force(true);
            FileLock lock = channel.tryLock();
            if (lock == null) throw LockException.alreadyLocked(file);
            return new DirectoryLock(channel, lock);
        } catch (IOException e) {
            try {
                channel.close();
            } catch (IOException again) {
                e.addSuppressed(again);
            }
            throw e;
        }
    }

    @Override
    public void close() throws IOException {
        try {
            if (lock.isValid()) lock.release();
        } finally {
            if (lockFile.isOpen()) lockFile.close();
        }
    }

    public boolean isValid() { return lock.isValid(); }

    public static class LockException extends IOException {

        private LockException(Path path, String message) { super(path.toAbsolutePath() + ": " + message); }

        public static LockException alreadyLocked(Path path) { return new LockException(path, "already locked (possibly by other Minecraft instance?)"); }
    }
}
