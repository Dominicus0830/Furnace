package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ServerItemCooldowns;

/**
 * Paper {@code Player.cooldowns}(2026-12-21): 플레이어의 아이템 재사용 대기 표는 서버 플레이어가 들고 있고, 이 보기는 공개 메서드를 전부 그 표로 넘긴다
 * ({@code EntityEdit.OnCooldowns} — 플레이어 주인 스레드). Paper 처럼 {@link ServerItemCooldowns} 이고, {@code addCooldown} 은 Paper 처럼
 * {@code PlayerItemCooldownEvent} 를 먼저 부른다(취소면 걸지 않고, 바뀐 틱으로 건다). 공개 필드 {@code tickCount} 는 서버 틱,
 * {@code cooldowns} 는 읽을 때의 사본(고칠 수 없는 지도 — 서버 표는 메서드로만 바꾼다). 클라이언트 알림은 서버가 한다.
 */
public final class NmsLinkedItemCooldowns extends ServerItemCooldowns implements NmsBoundView {

    private static final Map<ServerPlayer, NmsLinkedItemCooldowns> VIEWS = new WeakHashMap<>();
    private static final String KEY = "ItemCooldowns#";

    private final ServerPlayer player;

    private NmsLinkedItemCooldowns(ServerPlayer player) {
        super(player);
        this.player = player;
    }

    /** 필드 읽기: 플레이어마다 같은 보기(Paper 도 플레이어마다 하나다). */
    public static ItemCooldowns of(net.minecraft.world.entity.player.Player self) {
        if (!(self instanceof ServerPlayer sp)) throw new UnsupportedNmsCall("Player#cooldowns", "only server players have an item cooldown table");
        synchronized (VIEWS) {
            return VIEWS.computeIfAbsent(sp, NmsLinkedItemCooldowns::new);
        }
    }

    private Object edit(String what, String op, Item item, int ticks) {
        return player.furnaceCooldownsEdit("ItemCooldowns#" + what, op, item == null ? null : BuiltInRegistries.ITEM.getKey(item).toString(), ticks);
    }

    @Override
    public boolean furnaceBound() { return player != null; }

    @Override
    public Object furnaceBoundField(String key) {
        return switch (key) {
            case KEY + "tickCount" -> edit("tickCount", "tick", null, 0);
            case KEY + "cooldowns" -> snapshot();
            default -> throw new UnsupportedNmsCall(key, "no such cooldown field");
        };
    }

    @Override
    public void furnaceSetBoundField(String key, Object value) {
        if (!(KEY + "tickCount").equals(key)) throw new UnsupportedNmsCall(key, "the field is final");
        edit("tickCount", "setTick", null, (Integer) value);
    }

    /** 바닐라 {@code CooldownInstance(startTime, endTime)} 값으로 만든 사본(만드는 자는 패키지 전용이라 반사로). */
    @SuppressWarnings("unchecked")
    private Map<Item, Object> snapshot() {
        var all = (Map<String, int[]>) edit("cooldowns", "all", null, 0);
        var out = new LinkedHashMap<Item, Object>();
        try {
            var ctor = Class.forName("net.minecraft.world.item.ItemCooldowns$CooldownInstance").getDeclaredConstructor(int.class, int.class);
            ctor.setAccessible(true);
            for (var e : all.entrySet()) out.put(BuiltInRegistries.ITEM.get(ResourceLocation.parse(e.getKey())), ctor.newInstance(e.getValue()[0], e.getValue()[1]));
        } catch (ReflectiveOperationException e) {
            throw new UnsupportedNmsCall("ItemCooldowns#cooldowns", "cannot build a cooldown entry: " + e);
        }
        return Collections.unmodifiableMap(out);
    }

    @Override
    public boolean isOnCooldown(Item item) { return getCooldownPercent(item, 0.0F) > 0.0F; }

    /** 바닐라 식 그대로: (끝 − (지금 + partial)) / (끝 − 시작) 를 0~1 로. */
    @Override
    public float getCooldownPercent(Item item, float partialTick) {
        int[] span = (int[]) edit("getCooldownPercent", "span", item, 0);
        if (span == null) return 0.0F;
        int now = (Integer) edit("getCooldownPercent", "tick", null, 0);
        float total = (float) (span[1] - span[0]);
        float left = (float) span[1] - ((float) now + partialTick);
        return Mth.clamp(left / total, 0.0F, 1.0F);
    }

    @Override
    public void tick() { edit("tick", "tickAll", null, 0); }

    /** Paper ServerItemCooldowns.addCooldown: PlayerItemCooldownEvent 가 취소되지 않으면 그 틱으로 건다. */
    @Override
    public void addCooldown(Item item, int duration) {
        var bukkit = (org.bukkit.entity.Player) player.getBukkitEntity();
        var material = org.bukkit.Material.matchMaterial(BuiltInRegistries.ITEM.getKey(item).toString());
        var event = new io.papermc.paper.event.player.PlayerItemCooldownEvent(bukkit, material, duration);
        if (event.callEvent()) edit("addCooldown", "add", item, event.getCooldown());
    }

    @Override
    public void removeCooldown(Item item) { edit("removeCooldown", "remove", item, 0); }

    /** 서버가 이미 클라이언트에 알렸다. */
    @Override
    protected void onCooldownStarted(Item item, int duration) {}

    @Override
    protected void onCooldownEnded(Item item) {}
}
