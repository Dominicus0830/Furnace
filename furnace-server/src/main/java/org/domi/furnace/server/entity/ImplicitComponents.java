// 아이템으로 엔티티를 놓을 때(스폰 알·몹 양동이·알) 아이템 컴포넌트를 엔티티 값으로 옮긴다.
package org.domi.furnace.server.entity;

import java.util.function.Function;

/** Entity.applyImplicitComponents 의 변종·색 몫. components 는 아이템의 컴포넌트 값(패치 또는 기본값, 없으면 null). */
@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.Entity#applyImplicitComponents")
public interface ImplicitComponents {
    void applyImplicitComponents(Function<String, Object> components);

    /** Entity.get(DataComponentType): 전리품·발전 과제 조건의 components 가 견주는 값(아이템 컴포넌트와 같은 꼴). 없으면 null. */
    Object componentValue(String id);
}
