package net.minecraft.world.level.block;

/** 구리 골렘 조각상 블록(1.21.9). 상태 속성이 쓰는 자세 열거만 손으로 든다. */
class CopperGolemStatueBlock {

    /** 조각상 자세. 상수 이름·순서·직렬화 이름은 바닐라 1.21.10 과 같다. */
    public enum Pose implements net.minecraft.util.StringRepresentable {
        STANDING("standing"),
        SITTING("sitting"),
        RUNNING("running"),
        STAR("star");

        private final String name;

        Pose(String name) { this.name = name; }

        @Override
        public String getSerializedName() { return name; }

        /** 다음 자세(마지막 다음은 처음). */
        public Pose getNextPose() { return values()[(ordinal() + 1) % values().length]; }
    }
}
