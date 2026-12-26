package org.domi.furnace.compat.nms;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.domi.furnace.api.Furnace;

/**
 * 속성 레지스트리 shim(NMS shim 3번 묶음). 번호 순서는 서버 내장 레지스트리 목록({@code builtIn("minecraft:attribute")}, 서버가 정한 개수)이고, 기본값·범위는
 * Furnace 공개 API {@link org.domi.furnace.api.entity.attribute.Attribute}(서버 속성 표와 같다 — AttributeApiTest), 설명 키는 바닐라
 * {@code "attribute.name." + 경로}, 클라이언트 동기 여부는 바닐라 1.20.1 Attributes 정의다. 기본값 없는 레지스트리다.
 */
public final class NmsAttributes {

    private NmsAttributes() {}

    /** 바닐라 1.20.1 에서 setSyncable(true) 를 부르지 않는 속성. */
    private static final Set<String> NOT_SYNCED = Set.of("minecraft:generic.attack_damage", "minecraft:generic.attack_knockback",
            "minecraft:generic.follow_range", "minecraft:generic.knockback_resistance", "minecraft:zombie.spawn_reinforcements");

    private static volatile NmsMappedRegistry<Attribute> registry;

    public static Registry<Attribute> registry() { return mapped(); }

    private static NmsMappedRegistry<Attribute> mapped() {
        NmsMappedRegistry<Attribute> r = registry;
        if (r == null) {
            synchronized (NmsAttributes.class) {
                r = registry;
                if (r == null) {
                    r = new NmsMappedRegistry<>(Registries.ATTRIBUTE);
                    // 레지스트리 객체를 먼저 두고 값은 처음 읽을 때 만든다 — 값 클래스의 초기화가 BuiltInRegistries 필드를 읽어도 빈 값이 아니게(바닐라 부트스트랩 순서)
                    r.fillOnFirstRead(reg -> {
                        var ids = Furnace.server().gameRegistries().builtIn("minecraft:attribute");
                        if (ids.isEmpty()) throw new IllegalStateException("the server did not provide the attribute registry list");
                        for (String id : ids) {
                            var a = org.domi.furnace.api.entity.attribute.Attribute.find(id)
                                    .orElseThrow(() -> new IllegalStateException("server attribute without a definition: " + id));
                            String path = id.substring(id.indexOf(':') + 1);
                            reg.add(new ResourceLocation(id), new RangedAttribute("attribute.name." + path, a.defaultValue(), a.minValue(), a.maxValue())
                                    .setSyncable(!NOT_SYNCED.contains(id)));
                        }
                    });
                    registry = r;
                }
            }
        }
        return r;
    }

    /** 엔티티 종류의 기본 속성(속성 이름 → 기본값). 기본 속성이 없는 종류는 null. */
    public static java.util.Map<String, Double> defaults(String entityType) {
        return Furnace.server().gameRegistries().defaultEntityAttributes(entityType);
    }

    /** Attributes 상수용: 이름의 등록된 속성. */
    public static Attribute attribute(String id) {
        Attribute a = mapped().get(new ResourceLocation(id));
        if (a == null) throw new IllegalStateException("name missing from the server attribute registry: " + id);
        return a;
    }

    /** 등록된 속성의 이름. 플러그인이 직접 만든 속성은 바닐라처럼 "null". */
    public static String name(Attribute attribute) { return String.valueOf(mapped().getKey(attribute)); }

    /** 속성 → Furnace 속성(등록되지 않은 속성은 IllegalArgumentException — 플러그인이 직접 만든 속성은 서버에 없다). */
    public static org.domi.furnace.api.entity.attribute.Attribute furnace(Attribute attribute) {
        ResourceLocation id = mapped().getKey(attribute);
        if (id == null) throw new IllegalArgumentException("attribute not registered on the server: " + attribute.getDescriptionId());
        return org.domi.furnace.api.entity.attribute.Attribute.of(id.toString());
    }

    // ---------------------------------------------------------------- 수정자: 서버는 글자 id 로 구별한다

    /** 수정자 UUID → 서버의 수정자 id. */
    public static String furnaceId(UUID id) { return "minecraft:" + id; }

    /** 서버의 수정자 id → UUID. UUID 꼴이 아닌 id(다른 Furnace 플러그인의 것)는 늘 같은 UUID 로 바꾼다. */
    public static UUID uuid(String id) {
        try {
            return UUID.fromString(id.substring(id.indexOf(':') + 1));
        } catch (IllegalArgumentException e) {
            return UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    public static org.domi.furnace.api.entity.attribute.AttributeModifier furnace(AttributeModifier m) {
        return new org.domi.furnace.api.entity.attribute.AttributeModifier(furnaceId(m.getId()), m.getAmount(),
                org.domi.furnace.api.item.AttributeModifiers.Operation.values()[m.getOperation().toValue()]);
    }

    public static AttributeModifier nms(org.domi.furnace.api.entity.attribute.AttributeModifier m) {
        return new AttributeModifier(uuid(m.id()), m.id(), m.amount(), AttributeModifier.Operation.fromValue(m.operation().ordinal()));
    }
}
