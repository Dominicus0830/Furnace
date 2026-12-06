package ca.spottedleaf.moonrise.patches.collisions.world;

/** Paper(Moonrise) 월드의 충돌 면. Paper jar 의 같은 이름 인터페이스와 같은 멤버(서명 대조 2026-12-06). {@code Level} 이 구현한다. */
public interface CollisionLevel {

    int moonrise$getMinSection();

    int moonrise$getMaxSection();
}
