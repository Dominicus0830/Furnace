package org.bukkit.craftbukkit.util;

/** Paper Handleable: Craft 값이 감싼 NMS 값(레지스트리 값 형의 Craft 클래스가 구현한다). */
public interface Handleable<M> {

    M getHandle();
}
