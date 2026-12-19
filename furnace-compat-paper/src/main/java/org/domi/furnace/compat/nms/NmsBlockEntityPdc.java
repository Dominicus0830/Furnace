package org.domi.furnace.compat.nms;

/**
 * 필드 리다이렉트 대상(block-core.spec): Paper BlockEntity.persistentDataContainer 읽기. 몸은 블록 엔티티 shim 이 한 번 만들어 늘 같은 객체를 준다.
 * 스레드 규칙은 컨테이너 몸이 지킨다(월드의 보기는 호출마다 주인 region 에서, 읽기는 주인이 아니면 ThreadOwnershipException·쓰기는 예약).
 * Paper 의 필드는 비-final 이지만 새 컨테이너를 대입하는 플러그인은 지금 거절한다(쓰기 접근자 없음).
 */
public final class NmsBlockEntityPdc {

    private NmsBlockEntityPdc() {}

    public static org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer persistentDataContainer(net.minecraft.world.level.block.entity.BlockEntity self) {
        return self.furnacePersistentDataContainer();
    }
}
