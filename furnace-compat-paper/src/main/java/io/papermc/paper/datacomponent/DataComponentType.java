// Paper 1.21.3 API 의 선언과 같다.
package io.papermc.paper.datacomponent;

public interface DataComponentType extends org.bukkit.Keyed {
    boolean isPersistent();

    interface Valued<T> extends DataComponentType {}

    interface NonValued extends DataComponentType {}
}
