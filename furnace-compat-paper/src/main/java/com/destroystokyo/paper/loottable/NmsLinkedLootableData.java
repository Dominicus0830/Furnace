package com.destroystokyo.paper.loottable;

import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.minecraft.nbt.CompoundTag;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnLootable;
import org.domi.furnace.compat.nms.NmsBoundView;

/**
 * 바닐라(Paper) {@code lootableData()} 의 묶인 보기(2026-12-22): 상자류 블록 엔티티·상자 수레·상자 배마다 같은 객체. Paper 의
 * {@link PaperLootableInventoryData} 몸통을 그대로 쓰고, 마지막으로 채운 때·다음 채울 때·다시 채운 횟수 세 칸({@code => bound})은 월드에 있는 쪽이
 * 서버 용기의 {@code LootableData} 로(주인 스레드 규칙은 호스트가 지킨다), 월드 밖이면 이 객체의 자기 칸으로 돈다. 털어 간 플레이어 목록은 필드가 아니라
 * 목록이라 묶이지 않고 아래 메서드가 서버 조작으로 바로 보낸다(월드 밖이면 Paper 몸통). Paper 와 같은 패키지에 있어야 패키지 전용 메서드를 이을 수 있다.
 */
public final class NmsLinkedLootableData extends PaperLootableInventoryData implements NmsBoundView {

    private static final String KEY = "PaperLootableInventoryData#";
    private static final String ROOT = "Paper.LootableData";

    private final BooleanSupplier bound;
    private final BiFunction<String, OnLootable, Object> edit;

    /** @param bound 지금 서버 용기에 묶였는가(월드에 있는가) @param edit 서버 조작 하나(what = 오류 문구용 이름) */
    public NmsLinkedLootableData(BooleanSupplier bound, BiFunction<String, OnLootable, Object> edit) {
        super();
        this.bound = bound;
        this.edit = edit;
    }

    private Object call(String op, String key, Object value, UUID player) {
        return edit.apply(KEY + op, new OnLootable(op, key, value, player));
    }

    @Override
    public boolean furnaceBound() { return bound.getAsBoolean(); }

    @Override
    public Object furnaceBoundField(String key) { return call("get", field(key), null, null); }

    @Override
    public void furnaceSetBoundField(String key, Object value) { call("set", field(key), value, null); }

    private static String field(String key) {
        if (!key.startsWith(KEY)) throw new IllegalArgumentException(key);
        return key.substring(KEY.length());
    }

    @Override
    boolean hasPlayerLooted(UUID player) {
        return furnaceBound() ? Boolean.TRUE.equals(call("hasLooted", null, null, player)) : super.hasPlayerLooted(player);
    }

    @Override
    Long getLastLooted(UUID player) {
        return furnaceBound() ? (Long) call("lastLooted", null, null, player) : super.getLastLooted(player);
    }

    @Override
    void setPlayerLootedState(UUID player, boolean looted) {
        if (furnaceBound()) call("setLooted", null, looted, player);
        else super.setPlayerLootedState(player, looted);
    }

    @Override
    public void loadNbt(net.minecraft.world.level.storage.ValueInput base) {
        if (furnaceBound()) call("load", null, org.domi.furnace.compat.nms.NmsValueIo.tag(base).furnace(), null);
        else super.loadNbt(base);
    }

    @Override
    public void saveNbt(net.minecraft.world.level.storage.ValueOutput base) {
        if (!furnaceBound()) {
            super.saveNbt(base);
            return;
        }
        CompoundTag saved = CompoundTag.fromFurnace((org.domi.furnace.api.nbt.NbtCompound) call("save", null, null, null));
        if (!saved.contains(ROOT)) return;
        CompoundTag own = new CompoundTag();
        own.put(ROOT, saved.get(ROOT));
        org.domi.furnace.compat.nms.NmsValueIo.write(base, own);
    }
}
