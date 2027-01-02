package net.minecraft.world.level.block.state.properties;

/** 블록 상태 속성 값(Mojang 이름 shim). 상수 이름·순서·직렬화 이름은 바닐라 1.21.10 과 같다. */
enum SideChainPart {

    private final String name;

    SideChainPart(String name) { this.name = name; }

    @Override
    public String toString() { return getSerializedName(); }

    @Override
    public String getSerializedName() { return name; }

    public boolean isConnected() { return this != UNCONNECTED; }

    public boolean isConnectionTowards(SideChainPart part) { return this == CENTER || this == part; }

    public boolean isChainEnd() { return this != CENTER; }

    public SideChainPart whenConnectedToTheRight() { return this == UNCONNECTED || this == LEFT ? LEFT : CENTER; }

    public SideChainPart whenConnectedToTheLeft() { return this == UNCONNECTED || this == RIGHT ? RIGHT : CENTER; }

    public SideChainPart whenDisconnectedFromTheRight() { return this == UNCONNECTED || this == LEFT ? UNCONNECTED : RIGHT; }

    public SideChainPart whenDisconnectedFromTheLeft() { return this == UNCONNECTED || this == RIGHT ? UNCONNECTED : LEFT; }
}
