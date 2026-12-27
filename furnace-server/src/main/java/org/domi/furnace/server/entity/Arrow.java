// 바닐라 Arrow: 화살. 물약(potion)과 사용자 지정 효과를 실을 수 있고 맞은 생물에게 건다. 박힌 지 600틱이 지나면 사용자 지정 효과를 실은 화살은 보통 화살이 된다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.effect.Potions;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.item.PotionItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.Arrow")
public class Arrow extends AbstractArrow {
    public static final int DATA_EFFECT_COLOR = EntityDataIds.Arrow_ID_EFFECT_COLOR;

    /** 물약(없으면 minecraft:empty). 맞히면 지속 시간 1/8. */
    private String potion = PotionItems.EMPTY;
    /** 사용자 지정 효과(맞히면 그대로). */
    private final List<MobEffectInstance> effects = new ArrayList<>();
    /** 색이 효과에서 나온 것이 아니라 정해진 것인가. */
    private boolean fixedColor;

    public Arrow(ChunkLevel level, int id) { super(EntityType.ARROW, level, id); }

    /** Arrow(level, x, y, z). */
    public Arrow(ChunkLevel level, int id, double x, double y, double z) {
        this(level, id);
        setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_EFFECT_COLOR, SetEntityData.SERIALIZER_INT, -1);
    }

    /** 물약 이름. 없으면 null. */
    public String potion() { return potion.equals(PotionItems.EMPTY) ? null : potion; }

    /** 정해진 색(setFixedColor). 없으면 null. */
    public Integer customColor() { return fixedColor ? (Integer) color() : null; }

    public List<MobEffectInstance> customEffects() { return new ArrayList<>(effects); }

    /** 사용자 지정 효과만 바꾼다(바닐라 필드처럼 색은 그대로, 같은 효과는 한 번만). */
    public void customEffects(List<MobEffectInstance> list) {
        effects.clear();
        effects.addAll(new java.util.LinkedHashSet<>(list));
    }

    public int color() { return (Integer) entityData.get(DATA_EFFECT_COLOR); }

    /** 물약·사용자 지정 효과·정해진 색을 한꺼번에 정한다(null 은 없음). */
    public void setPotionContents(String potionId, List<MobEffectInstance> custom, Integer color) {
        potion = potionId == null ? PotionItems.EMPTY : potionId;
        effects.clear();
        effects.addAll(custom);
        if (color != null) setFixedColor(color);
        else updateColor();
    }

    /** Arrow.setEffectsFromItem: 물약 화살이면 아이템의 물약·효과·색을 싣고, 보통 화살이면 비운다. */
    public void setEffectsFromItem(ItemStack stack) {
        switch (ItemTools.itemName(stack)) {
            case "minecraft:tipped_arrow" -> {
                potion = PotionItems.potion(stack);
                effects.addAll(PotionItems.customEffects(stack.tag().nbt()));
                int color = stack.tag().contains("CustomPotionColor", 99) ? stack.tag().getInt("CustomPotionColor") : -1;
                if (color == -1) updateColor();
                else setFixedColor(color);
            }
            case "minecraft:arrow" -> clearEffects();
            default -> { }
        }
    }

    private void clearEffects() {
        potion = PotionItems.EMPTY;
        effects.clear();
        entityData.set(DATA_EFFECT_COLOR, -1);
    }

    public void setFixedColor(int color) {
        fixedColor = true;
        entityData.set(DATA_EFFECT_COLOR, color);
    }

    private void updateColor() {
        fixedColor = false;
        entityData.set(DATA_EFFECT_COLOR, potion() == null && effects.isEmpty() ? -1 : effectColor());
    }

    /** PotionUtils.getColor(getAllEffects(potion, effects)). */
    private int effectColor() {
        List<MobEffectInstance> all = Potions.effectsOf(potion);
        all.addAll(effects);
        return PotionItems.color(all);
    }

    /** Arrow.addEffect: 사용자 지정 효과를 더하고 색을 다시 센다. */
    public void addEffect(MobEffectInstance e) {
        if (!effects.contains(e)) effects.add(e);   // 바닐라는 집합
        entityData.set(DATA_EFFECT_COLOR, effectColor());
    }

    @Override
    public void tick() {
        super.tick();
        if (inGround && inGroundTime >= 600 && !effects.isEmpty()) {
            broadcastEntityEvent((byte) 0);
            clearEffects();
        }
    }

    /** 바닐라 Arrow.doPostHurtEffects: 물약 효과는 지속 시간 1/8(적어도 1틱), 사용자 지정 효과는 그대로. */
    @Override
    protected List<MobEffectInstance> hitEffects() {
        List<MobEffectInstance> out = new ArrayList<>();
        for (var e : Potions.effectsOf(potion)) out.add(new MobEffectInstance(e.effect(), Math.max(e.isInfiniteDuration() ? e.duration() : e.duration() / 8, 1), e.amplifier(), e.ambient(), e.visible()));
        for (var e : effects) out.add(e.deepCopy());
        return out;
    }

    @Override
    public ItemStack getPickupItem() {
        if (potion() == null && effects.isEmpty()) return new ItemStack(ItemContext.id("minecraft:item", "arrow"), 1);
        ItemStack stack = PotionItems.withCustomEffects(PotionItems.of("tipped_arrow", potion), effects);
        return fixedColor ? stack.edit(t -> t.putInt("CustomPotionColor", color())) : stack;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if (potion() != null) tag.putString("Potion", potion);
        if (fixedColor) tag.putInt("Color", color());
        if (!effects.isEmpty()) PotionItems.putCustomEffects(tag, effects);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Potion", 8)) potion = PotionItems.potion(tag.getString("Potion"));
        for (var e : PotionItems.customEffects(tag)) addEffect(e);
        if (tag.contains("Color", 99)) setFixedColor(tag.getInt("Color"));
        else updateColor();
    }
}
