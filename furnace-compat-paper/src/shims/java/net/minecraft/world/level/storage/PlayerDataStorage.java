package net.minecraft.world.level.storage;

import java.io.File;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.domi.furnace.compat.nms.NmsPlayerFiles;
import org.domi.furnace.compat.nms.NmsPluginPlayerFiles;

/**
 * 플레이어 저장 파일(Mojang 이름 shim). 서버의 것({@code PlayerList.playerIo})은 서버의 저장 줄에서 읽고 써 접속·퇴장 저장과 섞이지 않는다
 * ({@link NmsPlayerFiles} — 규칙은 docs/compat/offline-players-2026-12-22.md). 플러그인이 다른 월드 폴더로 만든 것은 Paper 처럼 그 폴더의 파일을 바로 읽고 쓴다
 * ({@link NmsPluginPlayerFiles}).
 */
class PlayerDataStorage {

    private final File playerDir;
    protected final com.mojang.datafixers.DataFixer fixerUpper;
    /** 플러그인이 만든 저장소의 파일(서버의 것이면 null). */
    private final NmsPluginPlayerFiles furnaceMade;

    /** 호환 모듈 전용. 재료는 저장 폴더다. */
    public PlayerDataStorage(org.domi.furnace.compat.nms.ShimCtor tag) {
        this.playerDir = (File) tag.payload();
        this.fixerUpper = net.minecraft.util.datafix.DataFixers.getDataFixer();
        this.furnaceMade = null;
    }

    /** Paper 생성자: 그 월드 폴더의 playerdata. 서버 월드의 손잡이면 서버 저장소와 같은 파일이므로 서버의 저장 줄을 쓴다. */
    public PlayerDataStorage(LevelStorageSource.LevelStorageAccess session, com.mojang.datafixers.DataFixer dataFixer) {
        this.fixerUpper = dataFixer;
        this.playerDir = session.getLevelPath(LevelResource.PLAYER_DATA_DIR).toFile();
        this.playerDir.mkdirs();
        this.furnaceMade = session.furnaceServerWorld() ? null : new NmsPluginPlayerFiles(playerDir);
    }

    public void save(Player player) {
        if (furnaceMade != null) furnaceMade.save(player);
        else NmsPlayerFiles.save(player);
    }

    /** 바닐라 load: 읽어서 {@code player.load(tag)} 하고 그 태그를 준다(없거나 못 읽으면 null). */
    public CompoundTag load(Player player) { return furnaceMade != null ? furnaceMade.load(player) : NmsPlayerFiles.load(player); }

    /** CraftBukkit getPlayerData: 그 이름(UUID)의 파일 태그만(없거나 못 읽으면 null). */
    public CompoundTag getPlayerData(String uuid) { return furnaceMade != null ? furnaceMade.read(uuid) : NmsPlayerFiles.read(uuid); }

    public File getPlayerDir() { return playerDir; }
}
