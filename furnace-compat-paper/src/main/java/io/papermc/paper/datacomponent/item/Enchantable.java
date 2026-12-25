// Paper 1.21.3 API 의 선언(시그니처)과 같다. 값 객체와 빌더의 구현은 org.domi.furnace.compat.paper.datacomponent.
package io.papermc.paper.datacomponent.item;

public interface Enchantable {
    static io.papermc.paper.datacomponent.item.Enchantable enchantable(int value) { return org.domi.furnace.compat.paper.datacomponent.DataComponentBridge.enchantable(value); }
    int value();
}
