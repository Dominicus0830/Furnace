package org.domi.furnace.compat.nms;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/**
 * 필드 리다이렉트 대상(spec 의 {@code =>} 줄): 바닐라 {@code builtInRegistryHolder} 필드(만들 때 레지스트리가 준 손잡이)를 shim 내장 레지스트리의
 * 같은 이름 손잡이로 보여 준다. 레지스트리는 얼어 있어 값이 바뀌지 않으니 어느 스레드에서 읽어도 된다(pure).
 */
public final class NmsRegistryHolders {

    private NmsRegistryHolders() {}

    /** 바닐라 EntityType.builtInRegistryHolder. */
    public static Holder.Reference<EntityType<?>> entityType(EntityType<?> self) {
        return BuiltInRegistries.ENTITY_TYPE.getHolder(EntityType.getKey(self)).orElseThrow();
    }
}
