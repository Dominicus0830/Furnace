// 바닐라 SavedData "world_border" — 차원 폴더의 data/world_border.dat({data: WorldBorder.Settings, DataVersion}).
package org.domi.furnace.server.world.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.world.WorldBorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BorderData {

    private static final Logger log = LoggerFactory.getLogger(BorderData.class);

    private BorderData() {}

    public static Path file(Path dimensionDir) { return dimensionDir.resolve("data").resolve("world_border.dat"); }

    public static boolean exists(Path dimensionDir) { return Files.isRegularFile(file(dimensionDir)); }

    /** 저장된 값. 파일이 없거나 읽지 못하면 null(바닐라 DimensionDataStorage 도 로그만 남기고 기본값을 쓴다). */
    public static WorldBorder.Settings read(Path dimensionDir) {
        Path file = file(dimensionDir);
        if (!Files.isRegularFile(file)) return null;
        try (InputStream in = Files.newInputStream(file)) {
            NbtCompound root = NbtIo.readGzip(in);
            WorldBorder.Settings s = root.contains("data") ? WorldBorder.Settings.read(root.getCompound("data")) : null;
            if (s == null) log.error(Lang.t("border.read-failed", file));
            return s;
        } catch (IOException | RuntimeException e) {
            log.error(Lang.t("border.read-failed", file), e);
            return null;
        }
    }

    public static void write(Path dimensionDir, WorldBorder.Settings settings) throws IOException {
        Path file = file(dimensionDir);
        Files.createDirectories(file.getParent());
        NbtCompound data = new NbtCompound();
        settings.write(data);
        NbtCompound root = new NbtCompound();
        root.putCompound("data", data);
        root.putInt("DataVersion", GameVersion.DATA_VERSION);
        Path tmp = Files.createTempFile(file.getParent(), "world_border", ".dat");
        try (OutputStream out = Files.newOutputStream(tmp)) {
            NbtIo.writeGzip(out, root, "");
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
