// region 플레이어들의 티켓이 어느 청크까지 어떤 틱을 주는가를 칠해 둔 표. 예전에는 청크마다·예약 틱 묶음마다·엔티티마다 매 틱 플레이어를 모두 훑고
// 둘레 아홉 칸의 강제 로드를 물었다 — 플레이어가 청크 경계를 넘거나 거리·티켓이 바뀔 때만 답이 달라지므로 그때만 다시 칠한다.
package org.domi.furnace.server.world;

import java.util.Arrays;

/** region 스레드 전용. 플레이어 몫만 정확히 담고, 레벨 31 티켓(강제 로드·플러그인)의 답은 물은 칸만 적어 둔다({@link #ticketBits}). */
final class TickRangeGrid {

    /** 플레이어 티켓이 주는 단계: 엔티티 섹션(시야), 엔티티 틱(시뮬레이션), 블록 틱(시뮬레이션 + 1), 그중 청크 단계까지 오르는 곳. */
    static final int SECTION = 1, ENTITY = 2, BLOCK_LEVEL = 4, BLOCK = 8;
    /** 레벨 31 티켓: 물어봤다 / 그 청크에 있다 / 둘레 한 칸 안에 있다. */
    static final int TICKET_KNOWN = 32, TICKET_HERE = 64, TICKET_NEAR = 128;
    /** 체비셰프 {@link Region#NATURAL_SPAWN_RANGE} 안에 플레이어가 있다(자연 스폰·무작위 틱 후보 — 128 블록 원은 부른 쪽이 본다). */
    static final int SPAWN_NEAR = 256;
    /** 같은 거리의 플레이어가 이미 서 있는 청크(한 청크에 여럿이면 한 번만 칠한다). */
    private static final int CENTER = 16;
    private static final int MAX_CELLS = 1 << 20;
    /** 플레이어 거리 밖으로 더 두는 칸 — 불러온 청크는 시야보다 두 칸 넓어, 그 고리의 티켓 답도 적어 둘 자리가 있게. */
    private static final int MARGIN = 3;

    // 지금 표를 만든 입력: [강제 로드 판, 플러그인 티켓 판, (청크 키, 네 거리와 붙잡는 거리)…]
    private long[] key = new long[8], next = new long[8];
    private int keyLen = -1, nextLen;

    private int minX, minZ, width, height;
    private short[] cells = new short[0];

    /** 새 입력을 적기 시작한다. */
    void begin(long forcedVersion, long pluginVersion) {
        next[0] = forcedVersion;
        next[1] = pluginVersion;
        nextLen = 2;
    }

    /** 티켓을 다는 플레이어 하나: 선 청크와 네 거리(체비셰프, 0~33). hold 는 칠하지 않고 바뀌었는지만 본다(청크를 붙잡는 거리). */
    void player(int cx, int cz, int section, int entity, int blockLevel, int block, int hold) {
        if (nextLen + 2 > next.length) next = Arrays.copyOf(next, next.length * 2);
        next[nextLen++] = Regionizer.chunkKey(cx, cz);
        next[nextLen++] = section | entity << 8 | blockLevel << 16 | (long) block << 24 | (long) hold << 32;
    }

    /** 입력이 앞과 같으면 그대로(거짓), 다르면 다시 칠한다(참). */
    boolean end() {
        if (nextLen == keyLen && Arrays.equals(next, 0, nextLen, key, 0, keyLen)) return false;
        long[] k = key;
        key = next;
        keyLen = nextLen;
        next = k.length < key.length ? new long[key.length] : k;
        paint();
        return true;
    }

    private void paint() {
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (int i = 2; i < keyLen; i += 2) {
            int cx = Regionizer.chunkX(key[i]), cz = Regionizer.chunkZ(key[i]), r = Region.NATURAL_SPAWN_RANGE;
            for (int s = 0; s < 32; s += 8) r = Math.max(r, (int) (key[i + 1] >> s) & 255);
            r += MARGIN;
            x0 = Math.min(x0, cx - r);
            x1 = Math.max(x1, cx + r);
            z0 = Math.min(z0, cz - r);
            z1 = Math.max(z1, cz + r);
        }
        if (keyLen <= 2 || (x1 - (long) x0 + 1) * (z1 - (long) z0 + 1) > MAX_CELLS) {
            width = height = 0;
            return;
        }
        minX = x0;
        minZ = z0;
        width = x1 - x0 + 1;
        height = z1 - z0 + 1;
        if (cells.length < width * height) cells = new short[width * height];
        else Arrays.fill(cells, 0, width * height, (short) 0);
        for (int i = 2; i < keyLen; i += 2) {
            int x = Regionizer.chunkX(key[i]) - minX, z = Regionizer.chunkZ(key[i]) - minZ, here = z * width + x;
            boolean usual = key[i + 1] == key[3];
            if (usual && (cells[here] & CENTER) != 0) continue;
            for (int b = 0; b < 4; b++) square(x, z, (int) (key[i + 1] >> 8 * b) & 255, 1 << b);
            square(x, z, Region.NATURAL_SPAWN_RANGE, SPAWN_NEAR);
            if (usual) cells[here] |= CENTER;
        }
    }

    private void square(int x, int z, int r, int bit) {
        for (int row = z - r; row <= z + r; row++) {
            for (int i = row * width + x - r, end = i + 2 * r; i <= end; i++) cells[i] |= (short) bit;
        }
    }

    /** 표가 플레이어 몫을 담고 있는가 — 거짓이면(너무 넓게 퍼진 region) 부른 쪽이 플레이어를 직접 훑는다. */
    boolean usable() { return width > 0 || keyLen == 2; }

    /** 그 청크의 칸 번호, 표 밖이면 -1(플레이어 거리 밖이라는 뜻). */
    int cell(int cx, int cz) {
        int x = cx - minX, z = cz - minZ;
        return x < 0 || z < 0 || x >= width || z >= height ? -1 : z * width + x;
    }

    int bits(int cell) { return cell < 0 ? 0 : cells[cell]; }

    /** 레벨 31 티켓의 답을 적어 둔다(강제 로드·플러그인 티켓 판이 바뀌면 표째로 버려진다). */
    void ticketBits(int cell, int bits) { if (cell >= 0) cells[cell] |= (short) (TICKET_KNOWN | bits); }
}
