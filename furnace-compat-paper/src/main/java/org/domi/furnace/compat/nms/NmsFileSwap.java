package org.domi.furnace.compat.nms;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;

/** 다 쓴 새 파일로 지금 파일을 바꾸고 전 것은 옛 파일로 남긴다(바닐라 {@code Util.safeReplaceOrMoveFile} 과 같은 순서·문구: 단계마다 열 번까지 다시). */
public final class NmsFileSwap {

    private NmsFileSwap() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(net.minecraft.Util.class);
    private static final int TRIES = 10;

    private interface Step { void run() throws IOException; }

    /** 바꿨으면 참. 마지막 단계가 실패하면 {@code keepFailed} 가 아닐 때 옛 파일을 제자리에 돌려놓는다. */
    public static boolean replace(Path current, Path fresh, Path old, boolean keepFailed) {
        if (Files.exists(current) && !retry("create backup " + old, done(() -> Files.deleteIfExists(old)), done(() -> Files.move(current, old)), () -> Files.isRegularFile(old))) return false;
        if (!retry("remove old " + current, done(() -> Files.deleteIfExists(current)), () -> !Files.exists(current))) return false;
        if (retry("replace " + current + " with " + fresh, done(() -> Files.move(fresh, current)), () -> Files.isRegularFile(current))) return true;
        if (!keepFailed) retry("restore " + current + " from " + old, done(() -> Files.move(old, current)), () -> Files.isRegularFile(current));
        return false;
    }

    private static BooleanSupplier done(Step step) {
        return () -> {
            try {
                step.run();
                return true;
            } catch (IOException e) {
                LOG.error("Failed to replace a file", e);
                return false;
            }
        };
    }

    private static boolean retry(String what, BooleanSupplier... steps) {
        for (int i = 0; i < TRIES; i++) {
            boolean all = true;
            for (BooleanSupplier s : steps) {
                if (!s.getAsBoolean()) {
                    all = false;
                    break;
                }
            }
            if (all) return true;
            LOG.error("Failed to {}, retrying {}/{}", what, i, TRIES);
        }
        LOG.error("Failed to {}, aborting, progress might be lost", what);
        return false;
    }
}
