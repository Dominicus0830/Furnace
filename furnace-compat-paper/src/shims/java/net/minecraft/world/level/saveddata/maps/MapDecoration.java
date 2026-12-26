package net.minecraft.world.level.saveddata.maps;

import net.minecraft.network.chat.Component;

/** 지도 위 표시 하나(Mojang 이름 shim, easy-nms E4c-2). */
class MapDecoration {

    private final Type type;
    private final byte x;
    private final byte y;
    private final byte rot;
    private final Component name;

    public MapDecoration(Type type, byte x, byte y, byte rot, Component name) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.rot = rot;
        this.name = name;
    }

    public byte getImage() { return type.getIcon(); }

    public Type getType() { return type; }

    public byte getX() { return x; }

    public byte getY() { return y; }

    public byte getRot() { return rot; }

    public boolean renderOnFrame() { return type.isRenderedOnFrame(); }

    public Component getName() { return name; }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof MapDecoration d && type == d.type && rot == d.rot && x == d.x && y == d.y && java.util.Objects.equals(name, d.name);
    }

    @Override
    public int hashCode() {
        int h = type.getIcon();
        h = 31 * h + x;
        h = 31 * h + y;
        h = 31 * h + rot;
        return 31 * h + java.util.Objects.hashCode(name);
    }

    /** 표시 종류(바닐라 순서 — 순번이 와이어의 그림 번호다). */
    public enum Type {
        PLAYER(false, true),
        FRAME(true, true),
        RED_MARKER(false, true),
        BLUE_MARKER(false, true),
        TARGET_X(true, false),
        TARGET_POINT(true, false),
        PLAYER_OFF_MAP(false, true),
        PLAYER_OFF_LIMITS(false, true),
        MANSION(true, 5393476, false),
        MONUMENT(true, 3830373, false),
        BANNER_WHITE(true, true),
        BANNER_ORANGE(true, true),
        BANNER_MAGENTA(true, true),
        BANNER_LIGHT_BLUE(true, true),
        BANNER_YELLOW(true, true),
        BANNER_LIME(true, true),
        BANNER_PINK(true, true),
        BANNER_GRAY(true, true),
        BANNER_LIGHT_GRAY(true, true),
        BANNER_CYAN(true, true),
        BANNER_PURPLE(true, true),
        BANNER_BLUE(true, true),
        BANNER_BROWN(true, true),
        BANNER_GREEN(true, true),
        BANNER_RED(true, true),
        BANNER_BLACK(true, true),
        RED_X(true, false);

        private final byte icon;
        private final boolean renderedOnFrame;
        private final int mapColor;
        private final boolean trackCount;

        Type(boolean renderedOnFrame, boolean trackCount) { this(renderedOnFrame, -1, trackCount); }

        Type(boolean renderedOnFrame, int mapColor, boolean trackCount) {
            this.trackCount = trackCount;
            this.icon = (byte) ordinal();
            this.renderedOnFrame = renderedOnFrame;
            this.mapColor = mapColor;
        }

        public byte getIcon() { return icon; }

        public boolean isRenderedOnFrame() { return renderedOnFrame; }

        public boolean hasMapColor() { return mapColor >= 0; }

        public int getMapColor() { return mapColor; }

        /** 범위 밖 번호는 바닐라 {@code Mth.clamp} 처럼 양 끝으로. */
        public static Type byIcon(byte id) { return values()[Math.max(0, Math.min(id, values().length - 1))]; }

        public boolean shouldTrackCount() { return trackCount; }
    }
}
