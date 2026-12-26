// 시험용 속성 수정자: 이름에서 늘 같은 UUID 를 만든다(플러그인 API AttributeModifier.idOf 와 같은 규칙).
package org.domi.furnace.server.attribute;

import java.util.UUID;

public final class TestModifiers {
    private TestModifiers() {}

    public static UUID id(String name) { return org.domi.furnace.api.entity.attribute.AttributeModifier.idOf(name); }

    public static AttributeModifier of(String name, double amount, int operation) { return new AttributeModifier(id(name), name, amount, operation); }
}
