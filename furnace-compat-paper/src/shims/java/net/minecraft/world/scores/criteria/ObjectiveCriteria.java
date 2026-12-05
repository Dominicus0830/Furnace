package net.minecraft.world.scores.criteria;

/** 점수판 기준 shim(Mojang 이름). 머리는 잠금 파일, 빠진 멤버는 전체 껍데기 합치기가 덧붙인다(12-05 — 패킷 빈 채움 shim 에서 옮김). */
class ObjectiveCriteria {

    /** 바닐라 표시 꼴(상수 순서·이름은 바닐라). */
    public enum RenderType implements net.minecraft.util.StringRepresentable {
        INTEGER("integer"),
        HEARTS("hearts");

        private final String id;

        RenderType(String id) { this.id = id; }

        public String getId() { return id; }

        @Override
        public String getSerializedName() { return id; }
    }
}
