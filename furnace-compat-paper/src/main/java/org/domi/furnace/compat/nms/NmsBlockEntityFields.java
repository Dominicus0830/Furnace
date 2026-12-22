package org.domi.furnace.compat.nms;

/**
 * 필드 리다이렉트 {@code => server} 의 블록 엔티티 대상(2026-12-06): 플러그인·복사 몸통의 {@code furnace.litTime} 같은 바닐라 블록 엔티티 원시형 필드 읽기·쓰기를
 * 그 칸 서버 블록 엔티티의 같은 이름 필드로 잇는다. key 는 {@code "바닐라단순클래스이름#필드"}. 스레드 규칙은 저장(saveWithFullMetadata)과 같다 —
 * 주인 스레드는 바로, 틱 스레드가 아닌 스레드는 주인 region 왕복, 다른 region·전역 스레드는 ThreadOwnershipException.
 * 월드 밖(손으로 만든) 블록 엔티티는 저장 꼴과 딸린 값에서({@link NmsDetachedFields}, 표에 없으면 UnsupportedNmsCall).
 */
public final class NmsBlockEntityFields {

    private NmsBlockEntityFields() {}

    public static Object named(net.minecraft.world.level.block.entity.BlockEntity self, String key) {
        return self.furnaceNamedField(key, key);
    }

    public static void setNamed(net.minecraft.world.level.block.entity.BlockEntity self, String key, Object value) {
        self.furnaceSetNamedField(key, key, value);
    }
}
