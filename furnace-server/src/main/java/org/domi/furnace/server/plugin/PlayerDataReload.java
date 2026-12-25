// Paper Player#loadData 의 입히기: 다시 읽은 플레이어 파일을 살아 있는 플레이어에 입힌다(Paper PlayerDataStorage.load → Entity.load).
// 접속 때 읽는 키를 같은 순서(속성 → 체력·효과 …)로 다시 읽는다. 게임 모드·차원·탈것은 읽지 않는다 — Paper 의 이 길(Entity.load)도 바꾸지 않는다.
// 서버 값은 Paper 와 같게 둔다: 효과·영속 데이터·레시피 책은 지우지 않고 덧쓴다(바닐라 readAdditionalSaveData 와 같다), 인벤토리·태그는 갈아 끼운다.
// Paper 는 일부(효과·고른 칸·능력·레시피 책·위치)를 클라이언트에 알리지 않아 화면이 어긋난다 — 여기서는 알려 맞춘다
// (docs/user-todo/entries/2026-12-17-player-load-data.md).
package org.domi.furnace.server.plugin;

import org.domi.furnace.server.entity.EnderChestInventory;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.recipe.RecipeManager;

public final class PlayerDataReload {

    private PlayerDataReload() {}

    /** 플레이어 주인 스레드에서 부른다. 파일이 없었으면(snapshot null) 아무것도 하지 않고 false. */
    public static boolean apply(Player p, PlayerData.Snapshot saved, RecipeManager recipes) {
        if (saved == null || saved.root() == null) return false;
        NbtCompound root = saved.root();
        additional(p, root, saved.slots(), recipes);
        p.loadTags(root);
        p.mergePersistentData(root);
        p.loadFire(root);
        p.loadMotion(root);
        // Entity.load 의 Pos·Rotation: Paper 는 서버 위치만 바꾸고 클라이언트는 다음 이동 검사에서 그 자리로 당겨진다. 저장된 차원은 보지 않는다.
        p.correctTo(saved.x(), saved.y(), saved.z(), saved.yaw(), saved.pitch());
        return true;
    }

    /**
     * 바닐라 {@code ServerPlayer#readAdditionalSaveData(tag)} 한 번(플레이어 주인 스레드). 서버의 읽기는 엔티티 공통 키(낙하 거리·공기 …)도 같이 읽어 없으면 기본값으로
     * 되돌리므로, 그 키는 {@code entityValues}(지금 값의 저장)로 채운다 — 바닐라의 이 메서드는 공통 키를 건드리지 않는다.
     */
    static void additional(Player p, NbtCompound tag, NbtCompound entityValues, java.util.Set<String> entityKeys, RecipeManager recipes) {
        NbtCompound root = new NbtCompound();
        tag.tags().forEach((k, v) -> { if (!entityKeys.contains(k)) root.tags().put(k, v); });
        entityValues.tags().forEach((k, v) -> { if (entityKeys.contains(k)) root.tags().put(k, v); });
        additional(p, root, PlayerData.readInventory(root), recipes);
    }

    private static void additional(Player p, NbtCompound root, org.domi.furnace.server.entity.ItemStack[] slots, RecipeManager recipes) {
        p.loadAttributes(root);   // 바닐라 순서: attributes → active_effects → Health
        p.vitals().reload(root);
        p.loadSleepTimer(root);
        int selected = root.getIntOr0("SelectedItemSlot");
        try (var held = p.menuLock().hold()) {   // 클라이언트 인벤토리는 다음 틱 broadcastChanges 가 맞춘다(Paper 와 같다)
            p.inventory().load(slots);
            if (selected >= 0 && selected < 9) p.inventory().setSelected(selected);
        }
        p.enderChest().load(PlayerData.enderItemsFromNbt(root, EnderChestInventory.SIZE));
        if (root.tags().get("recipeBook") instanceof NbtCompound book) p.recipeBook().merge(book, recipes);
        p.loadPlayHistory(root);
        p.loadEnteredNether(root);
        p.seenCredits = root.getBoolean("seenCredits");
        p.loadShoulders(root);
        ClientResync.heldSlot(p);
        ClientResync.abilities(p);
        p.send(p.recipeBook().initPacket());
    }
}
