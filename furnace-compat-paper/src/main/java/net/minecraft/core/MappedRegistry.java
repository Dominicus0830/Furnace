package net.minecraft.core;

/**
 * 바닐라 MappedRegistry(Mojang 이름 shim). Furnace 레지스트리 shim({@link org.domi.furnace.compat.nms.NmsMappedRegistry})이 모두 이 클래스라
 * 플러그인이 {@code (MappedRegistry<?>) registry} 로 캐스팅하고 {@code frozen} 필드를 리플렉션으로 풀 수 있다(Paper 에서 바이옴을 늦게 넣는 길 — Terra).
 * 얼림을 풀면 바이옴 레지스트리만 {@code register} 를 받는다(서버 바이옴 목록 끝에 붙는다).
 */
public abstract class MappedRegistry<T> implements WritableRegistry<T> {

    // 바닐라 필드 이름 그대로(플러그인이 리플렉션으로 바꾼다). 서버가 뜬 뒤의 레지스트리는 얼어 있다.
    private boolean frozen = true;

    protected MappedRegistry() {}

    /** Furnace: 지금 얼어 있는가(플러그인이 frozen 을 풀었으면 false). */
    protected final boolean furnaceFrozen() { return frozen; }

    /** 바닐라 freeze: 다시 얼린다. */
    @Override
    public Registry<T> freeze() {
        frozen = true;
        return this;
    }
}
