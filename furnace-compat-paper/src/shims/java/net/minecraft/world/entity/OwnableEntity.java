package net.minecraft.world.entity;

/** 주인이 있는 엔티티(길들인 동물·말, Mojang 이름). */
interface OwnableEntity {

    /**
     * 바닐라에서는 추상이고 하위 클래스의 {@code Entity#level()}(더 좁은 반환형)로 가는 다리 메서드를 컴파일러가 만든다. 서명표에는 그 다리가 없어
     * (합성 메서드) 여기서 잇는다. 플러그인이 만든 하위 클래스는 자기 다리를 가지므로 이 몸통을 쓰지 않는다.
     */
    default net.minecraft.world.level.EntityGetter level() { return ((Entity) (Object) this).level(); }
}
