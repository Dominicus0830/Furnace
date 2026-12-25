// Paper 1.21.3 API 의 선언과 같다.
package io.papermc.paper.datacomponent;

public interface BuildableDataComponent<C extends BuildableDataComponent<C, B>, B extends DataComponentBuilder<C>> {
    B toBuilder();
}
