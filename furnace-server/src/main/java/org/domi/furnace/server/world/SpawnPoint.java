// 월드 스폰(바닐라 LevelData.RespawnData). dimension 이 null 이면 이 값을 쥔 월드의 차원이다(추가 월드·자기 스폰을 받은 차원).
package org.domi.furnace.server.world;

public record SpawnPoint(int x, int y, int z, float yaw, float pitch, String dimension) {
    public SpawnPoint(int x, int y, int z, float yaw) { this(x, y, z, yaw, 0.0f, null); }

    public double playerX() { return x + 0.5; }
    public double playerY() { return y; }
    public double playerZ() { return z + 0.5; }
}
