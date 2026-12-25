package net.minecraft.world.food;

import net.minecraft.world.entity.player.Player;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * 플레이어의 허기·포화·소모(Mojang 이름 shim, NMS shim 5번 묶음). 값을 따로 들지 않는 보기다 — 읽을 때마다 서버 플레이어의 지금 값이고, 쓰면 서버의 같은 값이
 * 바뀐다(바닐라처럼 {@code Player#getFoodData()} 가 주는 것은 그 플레이어의 것이다). 필드는 {@code NmsFoodFields} 가 서버 값에 잇고 eat·틱·NBT 는 Paper
 * 몸통이 그 필드로 돈다. 접속하지 않은 플레이어는 UnsupportedNmsCall.
 * 플러그인이 {@code new FoodData()} 로 만든 것은 플레이어 없는 자기 값(바닐라 처음 값)을 든다.
 */
class FoodData {

    private final Player player;

    /** 호환 모듈 전용({@code Player#getFoodData()} 가 만든다). */
    public FoodData(Player player) { this.player = java.util.Objects.requireNonNull(player, "player"); }

    /** 플레이어 없는 허기의 값(이름 → 값). */
    private java.util.Map<String, Object> own;

    /** 바닐라 생성자: 어느 플레이어의 것도 아닌 새 허기. */
    public FoodData() {
        player = null;
        own = new java.util.HashMap<>(java.util.Map.of("foodLevel", 20, "saturationLevel", 5.0F, "exhaustionLevel", 0.0F, "tickTimer", 0,
                "saturatedRegenRate", 10, "unsaturatedRegenRate", 80, "starvationRate", 80));
    }

    /** 호환 모듈 전용: 이 허기의 플레이어(없으면 null). */
    public Player compatPlayer() { return player; }

    /** 호환 모듈 전용: 플레이어 없는 허기의 값. */
    public java.util.Map<String, Object> furnaceOwn() { return own; }

    private org.domi.furnace.api.entity.Player handle() {
        if (player.getBukkitEntity() instanceof org.bukkit.craftbukkit.entity.CraftPlayer cp) return cp.furnaceHandle();
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("FoodData", "only a connected player has food data");
    }

    private org.domi.furnace.api.internal.ChunkInternals.FoodState state() {
        try {
            return NmsChunks.bridge().foodNow(handle());
        } catch (IllegalArgumentException e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("FoodData", e.getMessage());
        }
    }

    private void set(int field, float value) { NmsChunks.bridge().setFoodFieldNow(handle(), field, value); }

    public int getFoodLevel() { return own != null ? (Integer) own.get("foodLevel") : state().level(); }

    public float getSaturationLevel() { return own != null ? (Float) own.get("saturationLevel") : state().saturation(); }

    public boolean needsFood() { return getFoodLevel() < 20; }

    /** 서버는 0..20 으로 자른다(바닐라는 그대로 넣는다 — user-todo). 다른 두 값은 건드리지 않는다. */
    public void setFoodLevel(int level) {
        if (own != null) own.put("foodLevel", level);
        else set(0, level);
    }

    public void setSaturation(float saturation) {
        if (own != null) own.put("saturationLevel", saturation);
        else set(1, saturation);
    }

    /** 바닐라 addExhaustion: 최대 40. 서버 안에서 한 번에 더한다. */
    public void addExhaustion(float exhaustion) {
        if (own != null) own.put("exhaustionLevel", Math.min((Float) own.get("exhaustionLevel") + exhaustion, 40.0F));
        else NmsChunks.bridge().addExhaustionNow(handle(), exhaustion);
    }
}
