package net.minecraft.world.level.storage;

import java.io.File;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.domi.furnace.compat.nms.NmsPlayerFiles;

/**
 * 플레이어 저장 파일(Mojang 이름 shim, {@code PlayerList.playerIo}). 파일은 서버의 저장 줄에서 읽고 써 접속·퇴장 저장과 섞이지 않는다
 * ({@link NmsPlayerFiles} — 규칙은 docs/compat/offline-players-2026-12-22.md). 바닐라 생성자는 없다(다른 폴더의 저장소를 만드는 길).
 */
class PlayerDataStorage {

    private final File playerDir;

    /** 호환 모듈 전용. 재료는 저장 폴더다. */
    public PlayerDataStorage(org.domi.furnace.compat.nms.ShimCtor tag) { this.playerDir = (File) tag.payload(); }

    public void save(Player player) { NmsPlayerFiles.save(player); }

    public Optional<CompoundTag> load(Player player) { return NmsPlayerFiles.load(player); }

    public Optional<CompoundTag> load(String name, String uuid) { return NmsPlayerFiles.load(name, uuid); }

    public File getPlayerDir() { return playerDir; }
}
