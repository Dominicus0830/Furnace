// 속성 수정자 하나(바닐라 AttributeModifier 의 값). 같은 속성에서 겹치지 않는 UUID, 이름, 양, 연산을 가진다. 불변.
// 연산은 아이템 attribute_modifiers 와 같은 {@link AttributeModifiers.Operation} 이다.
// 값은 ((기본 + Σ ADD_VALUE) + 기본×Σ ADD_MULTIPLIED_BASE) × Π(1 + ADD_MULTIPLIED_TOTAL) 이다.
package org.domi.furnace.api.entity.attribute;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import org.domi.furnace.api.item.AttributeModifiers;
import org.domi.furnace.api.item.AttributeModifiers.Operation;

/**
 * @param id        같은 수정자인지 가리는 UUID. 플러그인은 정해 둔 값을 쓰거나 {@link #idOf} 로 만든다
 * @param name      저장본에 함께 적히는 이름. 겹쳐도 되고 수정자를 가리는 데 쓰지 않는다
 * @param amount    양. NaN·무한대도 막지 않는다(Bukkit 과 같다). 속성 값은 마지막에 범위로 잘린다
 * @param operation 연산
 */
public record AttributeModifier(UUID id, String name, double amount, Operation operation) {

    public AttributeModifier {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(operation, "operation");
    }

    /** 이름에서 만든 UUID({@link #idOf})를 쓰는 수정자. 같은 이름이면 같은 수정자다. */
    public AttributeModifier(String name, double amount, Operation operation) { this(idOf(name), name, amount, operation); }

    /** 이름으로 정해지는 UUID(같은 이름이면 늘 같다). */
    public static UUID idOf(String name) { return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)); }

    /** 아이템 쪽 항목으로 바꾼다(slot 은 any, mainhand 등. {@link AttributeModifiers.Entry}). 항목의 id 에는 UUID 를 적는다. */
    public AttributeModifiers.Entry toEntry(Attribute attribute, String slot) {
        return new AttributeModifiers.Entry(attribute.key(), id.toString(), amount, operation, slot);
    }

    /** 아이템 항목에서 속성·슬롯을 떼고 수정자만 가져온다. 항목 id 가 UUID 꼴이면 그것, 아니면 이름에서 만든 UUID 다. */
    public static AttributeModifier of(AttributeModifiers.Entry e) {
        String path = e.id().startsWith("minecraft:") ? e.id().substring(10) : e.id();
        if (path.length() == 36) {
            try {
                return new AttributeModifier(UUID.fromString(path), e.id(), e.amount(), e.operation());
            } catch (IllegalArgumentException x) {
                // UUID 가 아니면 이름으로
            }
        }
        return new AttributeModifier(e.id(), e.amount(), e.operation());
    }
}
