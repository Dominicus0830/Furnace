// 바닐라 Arrow: 화살. 물약 효과(색)를 실을 수 있고 맞은 생물에게 효과를 건다. 
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.Arrow")
public class Arrow extends AbstractArrow {
    public static final int DATA_EFFECT_COLOR = EntityDataIds.Arrow_ID_EFFECT_COLOR;

    public Arrow(ChunkLevel level, int id) { super(EntityType.ARROW, level, id); }

    /** Arrow(level, x, y, z, pickupItem, firingWeapon): 위치에 만든다. */
    public Arrow(ChunkLevel level, int id, double x, double y, double z) {
        this(level, id);
        setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_EFFECT_COLOR, SetEntityData.SERIALIZER_INT, -1);
    }

    /** 물약(potion) 효과(맞히면 지속 시간 1/8)와 사용자 지정(custom) 효과(그대로). */
    private final java.util.List<org.domi.furnace.server.effect.MobEffectInstance> effects = new java.util.ArrayList<>(), custom = new java.util.ArrayList<>();

    private String potion;
    private Integer customColor;
    /** potion_contents 의 custom_name(1.21.2~)만 있는 화살도 "비지 않은" 내용물이라 색이 -1 이 아니라 물 색이다. */
    private boolean named;

    public String potion() { return potion; }

    public Integer customColor() { return customColor; }

    public java.util.List<org.domi.furnace.server.effect.MobEffectInstance> customEffects() { return new java.util.ArrayList<>(custom); }

    public int color() { return (Integer) entityData.get(DATA_EFFECT_COLOR); }

    /** 바닐라 setPotionContents: 기본 물약 + 사용자 지정 효과 + 사용자 지정 색. 비면 색 -1, 아니면 PotionContents.getColor. */
    public void setPotionContents(String potionId, java.util.List<org.domi.furnace.server.effect.MobEffectInstance> customList, Integer color) {
        potion = potionId;
        effects.clear();
        if (potionId != null) for (var e : org.domi.furnace.server.effect.Potions.effectsOf(potionId)) effects.add(e.deepCopy());
        custom.clear();
        custom.addAll(customList);
        customColor = color;
        updateColor();
    }

    /** Arrow.updateColor: 내용물이 비면 -1, 아니면 PotionContents.getColor(사용자 지정 색, 없으면 효과 색 평균). */
    private void updateColor() {
        int color = -1;
        if (customColor != null) color = customColor;
        else if (potion != null || named || !custom.isEmpty()) {
            java.util.List<org.domi.furnace.server.effect.MobEffectInstance> all = new java.util.ArrayList<>(effects);
            all.addAll(custom);
            color = Creeper.effectsColor(all);
        }
        entityData.set(DATA_EFFECT_COLOR, color);
    }

    /** Arrow.addEffect: 사용자 지정 효과를 더하고 색을 다시 센다. */
    public void addEffect(org.domi.furnace.server.effect.MobEffectInstance e) {
        custom.add(e);
        updateColor();
    }

    /** Arrow(level, owner, pickupItem, weapon): 줍는 아이템의 potion_contents(물부리 화살)를 싣고 색을 맞춘다. */
    public void setPotionFromItem(ItemStack pickup) {
        if (!(org.domi.furnace.server.item.ItemTools.component(pickup, "minecraft:potion_contents") instanceof java.util.Map<?, ?> pc)) return;
        var list = new java.util.ArrayList<org.domi.furnace.server.effect.MobEffectInstance>();
        if (pc.get("custom_effects") instanceof java.util.List<?> ce) for (Object o : ce) if (o instanceof java.util.Map<?, ?> m) list.add(Consuming.fromMap(m));
        named = pc.get("custom_name") instanceof String;
        setPotionContents(pc.get("potion") instanceof String id ? id : null, list, pc.get("custom_color") instanceof Number n ? n.intValue() : null);
    }

    /** Arrow.setPickupItemStack: 줍는 아이템을 바꾸면 효과·색을 새 스택의 potion_contents 로 다시 정한다(일반 화살이면 색 -1). */
    @Override
    public void setPickupItemStack(ItemStack stack) {
        super.setPickupItemStack(stack);
        effects.clear();
        custom.clear();
        potion = null;
        customColor = null;
        named = false;
        entityData.set(DATA_EFFECT_COLOR, -1);
        setPotionFromItem(getPickupItem());
    }

    /** 바닐라 Arrow.doPostHurtEffects: 지속 시간에 줍는 아이템의 potion_duration_scale(없으면 1, 물약 화살은 0.125)을 곱한다(0·무한은 그대로, 최소 1). */
    @Override
    protected java.util.List<org.domi.furnace.server.effect.MobEffectInstance> hitEffects() {
        float scale = org.domi.furnace.server.item.ItemTools.component(getPickupItem(), "minecraft:potion_duration_scale") instanceof Number n ? n.floatValue() : 1.0F;
        var out = new java.util.ArrayList<org.domi.furnace.server.effect.MobEffectInstance>(effects.size() + custom.size());
        for (var e : effects) out.add(scaled(e, scale));
        for (var e : custom) out.add(scaled(e, scale));
        return out;
    }

    private static org.domi.furnace.server.effect.MobEffectInstance scaled(org.domi.furnace.server.effect.MobEffectInstance e, float scale) {
        var copy = e.deepCopy();
        if (e.isInfiniteDuration() || e.duration() == 0) return copy;
        return new org.domi.furnace.server.effect.MobEffectInstance(e.effect(), Math.max((int) Math.floor(e.duration() * scale), 1), e.amplifier(), e.ambient(), e.visible(), e.showIcon());
    }

    @Override
    protected ItemStack getDefaultPickupItem() { return new ItemStack(ItemContext.id("minecraft:item", "arrow"), 1); }
}
