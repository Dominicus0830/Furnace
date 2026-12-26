package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.InventoryView;

/**
 * 창 공통 규칙(Paper 와 같은 이름 — T-264). 칸 번호 변환·칸 종류는 1.20.1 {@link InventoryView} 가 갖는다.
 * 1.21 에서 인터페이스였을 때의 이름이라 옮겨 온 코드(ApiInterfaces 의 상위 호출 대체)가 이 클래스를 가리킨다.
 */
public abstract class CraftAbstractInventoryView extends InventoryView {

    public CraftAbstractInventoryView() {}
}
