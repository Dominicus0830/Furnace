package net.minecraft.world.effect;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.world.entity.LivingEntity;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * 상태 효과(Mojang 이름 shim, easy-nms E4c-1b). 읽기 멤버만 — 분류·색·즉시 여부·번역 키·이름. 값은 {@link MobEffects}·{@code BuiltInRegistries.MOB_EFFECT}
 * 의 같은 객체다. 틱 동작(applyEffectTick 등)은 서버가 하므로 두지 않았다(부르면 없는 멤버).
 * 속성 수정자 표({@code attributeModifiers})는 바닐라 MobEffects 정의대로 서버 효과 데이터({@code GameRegistries#mobEffectAttributeModifiers})에서
 * 채워지고, 섞기 시간·추가 소리·필요 기능 플래그는 바닐라 정의 값이다. 플러그인이 새 효과를 만들어도 레지스트리에 넣을 수 없는 것은 바닐라와 같다(얼어 있다).
 */
public class MobEffect {

    /** 속성 → 증폭 0 의 수정자(바닐라처럼 HashMap). */
    private final Map<Attribute, AttributeModifier> attributeModifiers = new java.util.HashMap<>();
    private final MobEffectCategory category;
    private final int color;
    private String descriptionId;
    private Supplier<MobEffectInstance.FactorData> factorDataFactory = () -> null;

    protected MobEffect(MobEffectCategory category, int color) {
        this.category = category;
        this.color = color;
    }

    /** 효과의 한 번 동작(재생·독·시듦·허기·포화·즉시 치유와 피해): Paper 몸통 그대로. 서버가 틱마다 하는 것과 따로, 플러그인이 직접 부를 때만 돈다. */
    public void applyEffectTick(LivingEntity entity, int amplifier) { furnacePaperApplyEffectTick(entity, amplifier); }

    @org.domi.furnace.compat.nms.NmsPaperBody("applyEffectTick")
    private void furnacePaperApplyEffectTick(LivingEntity entity, int amplifier) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("MobEffect#applyEffectTick", "the generated shells are not on the class path");
    }

    /** 즉시 효과인가. 바닐라처럼 기본 false — 즉시 치유·피해·포화는 {@link InstantenousMobEffect}. */
    public boolean isInstantenous() { return false; }

    public MobEffectCategory getCategory() { return category; }

    public boolean isBeneficial() { return category == MobEffectCategory.BENEFICIAL; }

    public int getColor() { return color; }

    /** 바닐라 Util.makeDescriptionId("effect", 레지스트리 이름) — 등록되지 않은 효과면 "effect.unregistered_sadface". */
    protected String getOrCreateDescriptionId() {
        if (descriptionId == null) {
            ResourceLocation k = BuiltInRegistries.MOB_EFFECT.getKey(this);
            descriptionId = k == null ? "effect.unregistered_sadface" : "effect." + k.getNamespace() + "." + k.getPath().replace('/', '.');
        }
        return descriptionId;
    }

    public String getDescriptionId() { return getOrCreateDescriptionId(); }

    public Component getDisplayName() { return Component.translatable(getDescriptionId()); }

    /** 바닐라 번호(1부터). 없는 번호면 null. */
    public static MobEffect byId(int id) { return BuiltInRegistries.MOB_EFFECT.byId(id); }

    public static int getId(MobEffect effect) { return BuiltInRegistries.MOB_EFFECT.getId(effect); }

    public static int getIdFromNullable(MobEffect effect) { return BuiltInRegistries.MOB_EFFECT.getId(effect); }

    public Optional<MobEffectInstance.FactorData> createFactorData() { return Optional.ofNullable(factorDataFactory.get()); }

    public MobEffect setFactorDataFactory(Supplier<MobEffectInstance.FactorData> factory) {
        this.factorDataFactory = factory;
        return this;
    }

    public MobEffect addAttributeModifier(Attribute attribute, String uuid, double amount, AttributeModifier.Operation operation) {
        attributeModifiers.put(attribute, new AttributeModifier(UUID.fromString(uuid), this::getDescriptionId, amount, operation));
        return this;
    }

    public Map<Attribute, AttributeModifier> getAttributeModifiers() { return attributeModifiers; }

    public void removeAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        for (Map.Entry<Attribute, AttributeModifier> e : attributeModifiers.entrySet()) {
            AttributeInstance instance = attributes.getInstance(e.getKey());
            if (instance != null) instance.removeModifier(e.getValue());
        }
    }

    public void addAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        for (Map.Entry<Attribute, AttributeModifier> e : attributeModifiers.entrySet()) {
            AttributeInstance instance = attributes.getInstance(e.getKey());
            if (instance != null) {
                AttributeModifier m = e.getValue();
                instance.removeModifier(m);
                instance.addPermanentModifier(new AttributeModifier(m.getId(), getDescriptionId() + " " + amplifier, getAttributeModifierValue(amplifier, m), m.getOperation()));
            }
        }
    }

    /** 증폭 단계에 맞춘 수정자의 양. */
    public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) { return modifier.getAmount() * (double) (amplifier + 1); }
}
