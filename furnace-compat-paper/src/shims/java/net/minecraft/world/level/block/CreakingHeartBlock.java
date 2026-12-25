package net.minecraft.world.level.block;

/** 삐걱거리는 심장(1.21.3 새 블록). 상태 값 열거형만 손으로 둔다 — 상수 순서와 이름은 바닐라 정적 초기화와 같다. */
class CreakingHeartBlock {

    public enum CreakingHeartState implements net.minecraft.util.StringRepresentable {
        DISABLED("disabled"), DORMANT("dormant"), ACTIVE("active");

        private final String name;

        CreakingHeartState(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }
    }
}
