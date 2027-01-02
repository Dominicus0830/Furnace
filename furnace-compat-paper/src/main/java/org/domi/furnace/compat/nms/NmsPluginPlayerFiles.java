package org.domi.furnace.compat.nms;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.entity.player.Player;
import org.domi.furnace.compat.i18n.CompatLang;

/**
 * 플러그인이 따로 연 월드 폴더의 플레이어 파일(Paper {@code PlayerDataStorage} 몸통과 같은 규칙: 임시 파일에 쓰고 바꿔치기, 못 읽으면 망가진 파일을 옮겨 두고 .dat_old).
 * 서버 월드의 파일은 {@link NmsPlayerFiles} 다.
 */
public record NmsPluginPlayerFiles(File dir) {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(net.minecraft.world.level.storage.PlayerDataStorage.class);
    private static final java.time.format.DateTimeFormatter STAMP = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", java.util.Locale.ROOT);

    public void save(Player player) {
        if (org.spigotmc.SpigotConfig.disablePlayerDataSaving) return;
        try {
            CompoundTag tag = player.furnaceSaveWithoutId(new CompoundTag());
            Path folder = dir.toPath();
            String id = player.getStringUUID();
            Path temp = Files.createTempFile(folder, id + "-", ".dat");
            NbtIo.writeCompressed(tag, temp);
            NmsFileSwap.replace(folder.resolve(id + ".dat"), temp, folder.resolve(id + ".dat_old"), false);
        } catch (Exception e) {
            LOG.warn("Failed to save player data for {}", player.getScoreboardName(), e);
        }
    }

    /** 읽어서 {@code player.load(tag)}. */
    public Optional<CompoundTag> load(Player player) {
        return load(player.getName().getString(), player.getStringUUID()).map(tag -> {
            player.furnaceLoad(tag);
            return tag;
        });
    }

    public Optional<CompoundTag> load(String name, String uuid) {
        Optional<CompoundTag> tag = read(name, uuid, ".dat");
        if (tag.isEmpty()) keepBroken(name, uuid);
        return tag.or(() -> read(name, uuid, ".dat_old"));
    }

    private void keepBroken(String name, String uuid) {
        Path from = dir.toPath().resolve(uuid + ".dat");
        if (!Files.isRegularFile(from)) return;
        try {
            Files.copy(from, dir.toPath().resolve(uuid + "_corrupted_" + java.time.LocalDateTime.now().format(STAMP) + ".dat"),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        } catch (Exception e) {
            LOG.warn("Failed to copy the player.dat file for {}", name, e);
        }
    }

    private Optional<CompoundTag> read(String name, String uuid, String suffix) {
        File file = new File(dir, uuid + suffix);
        boolean offline = false;
        if (org.bukkit.Bukkit.getOnlineMode() && !file.exists()) {
            file = new File(dir, UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)) + suffix);
            if (file.exists()) {
                offline = true;
                LOG.warn(CompatLang.t("compat.player-file-offline-uuid", name));
            }
        }
        if (!file.isFile()) return Optional.empty();
        try {
            CompoundTag tag = NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap());
            if (offline) file.renameTo(new File(file.getPath() + ".offline-read"));   // Paper: 한 번 읽은 오프라인 파일은 이름을 바꿔 둔다
            return Optional.of(tag);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Failed to load player data for {}", name);
            return Optional.empty();
        }
    }
}
