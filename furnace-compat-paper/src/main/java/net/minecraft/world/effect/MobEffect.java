package net.minecraft.world.effect;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;

/**
 * 상태 효과(Mojang 이름 shim, easy-nms E4c-1b). 읽기 멤버만 — 분류·색·즉시 여부·번역 키·이름. 값은 {@link MobEffects}·{@code BuiltInRegistries.MOB_EFFECT}
 * 의 같은 객체다. 틱 동작(applyEffectTick 등)은 서버가 하므로 두지 않았다(부르면 없는 멤버).
 * 속성 수정자 표({@code attributeModifiers})는 바닐라 MobEffects 정의대로 서버 효과 데이터({@code GameRegistries#mobEffectAttributeModifiers})에서
 * 채워지고, 섞기 시간·추가 소리·필요 기능 플래그는 바닐라 정의 값이다. 플러그인이 새 효과를 만들어도 레지스트리에 넣을 수 없는 것은 바닐라와 같다(얼어 있다).
 */
public class MobEffect {

    /** 바닐라처럼 공개 필드 — 속성 → 수정자 틀(바닐라처럼 fastutil 해시 맵이라 순회 순서도 같다). */
    public final Map<Holder<Attribute>, AttributeTemplate> attributeModifiers = new Object2ObjectOpenHashMap<>();
    private final MobEffectCategory category;
    private final int color;
    private String descriptionId;
    private int blendDurationTicks;
    private Optional<SoundEvent> soundOnAdded = Optional.empty();
    private FeatureFlagSet requiredFeatures = FeatureFlags.VANILLA_SET;

    protected MobEffect(MobEffectCategory category, int color) {
        this.category = category;
        this.color = color;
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

    public int getBlendDurationTicks() { return blendDurationTicks; }

    public MobEffect setBlendDuration(int blendDuration) {
        this.blendDurationTicks = blendDuration;
        return this;
    }

    public MobEffect withSoundOnAdded(SoundEvent sound) {
        this.soundOnAdded = Optional.of(sound);
        return this;
    }

    public MobEffect requiredFeatures(FeatureFlag... requiredFeatures) {
        this.requiredFeatures = FeatureFlags.REGISTRY.subset(requiredFeatures);
        return this;
    }

    public FeatureFlagSet requiredFeatures() { return requiredFeatures; }

    public MobEffect addAttributeModifier(Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        this.attributeModifiers.put(attribute, new AttributeTemplate(id, amount, operation));
        return this;
    }

    public void createModifiers(int amplifier, BiConsumer<Holder<Attribute>, AttributeModifier> output) {
        this.attributeModifiers.forEach((holder, template) -> output.accept(holder, template.create(amplifier)));
    }

    public void removeAttributeModifiers(AttributeMap attributeMap) {
        for (Map.Entry<Holder<Attribute>, AttributeTemplate> e : this.attributeModifiers.entrySet()) {
            AttributeInstance instance = attributeMap.getInstance(e.getKey());
            if (instance != null) instance.removeModifier(e.getValue().id());
        }
    }

    public void addAttributeModifiers(AttributeMap attributeMap, int amplifier) {
        for (Map.Entry<Holder<Attribute>, AttributeTemplate> e : this.attributeModifiers.entrySet()) {
            AttributeInstance instance = attributeMap.getInstance(e.getKey());
            if (instance != null) {
                instance.removeModifier(e.getValue().id());
                instance.addPermanentModifier(e.getValue().create(amplifier));
            }
        }
    }

    /** 바닐라 MobEffect.AttributeTemplate — 증폭 0 의 수정자 틀. */
    public record AttributeTemplate(ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        public AttributeModifier create(int amplifier) {
            return new AttributeModifier(this.id, this.amount * (double) (amplifier + 1), this.operation);
        }
    }
}
