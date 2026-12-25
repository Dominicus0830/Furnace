// 플레이어 주변 블록 판정(소유 region 스레드 전용) — 물에 닿음·눈이 물속·매달림·발밑 블록.
// 바닐라 Entity.updateFluidHeightAndDoFluidPushing / updateFluidOnEyes / LivingEntity.onClimbable / getOnPosLegacy 를 따른다.
package org.domi.furnace.server.world;

import java.util.Set;
import org.domi.furnace.server.world.gen.feature.BlockTags;

public final class PlayerProbe {

    /** (x,y,z) 의 블록 state id. 청크가 없으면 -1. */
    @FunctionalInterface
    public interface Blocks {
        int stateAt(int x, int y, int z);
    }

    public static final double WIDTH = 0.6;
    public static final double HEIGHT_STANDING = 1.8, HEIGHT_CROUCHING = 1.5;
    public static final double EYE_STANDING = 1.62, EYE_CROUCHING = 1.27;

    private final BlockRegistry registry;
    /** 한 태그 표에서 만든 블록 이름 집합(데이터 팩 리로드로 표가 바뀌면 다음 물음에서 다시 만든다). */
    private record TagSets(org.domi.furnace.server.net.registry.TagSet src, Set<String> climbable, Set<String> fences, Set<String> walls,
                           Set<String> fenceGates) {}

    private volatile TagSets tagSets;
    /** state id → 물 양(0 = 물 없음, 1..8 = FluidState.getAmount). 처음 볼 때 채운다(-1 = 아직 모름). */
    private final byte[] waterAmount;

    public PlayerProbe(BlockRegistry registry) {
        this.registry = registry;
        this.tagSets = buildTagSets();
        this.waterAmount = new byte[Math.max(1, registry.totalStateCount())];
        java.util.Arrays.fill(waterAmount, (byte) -1);
    }

    private static TagSets buildTagSets() {
        var src = org.domi.furnace.server.item.ItemContext.gameplayTags();
        BlockTags tags = BlockTags.get();
        return new TagSets(src, Set.copyOf(tags.blocksOf("minecraft:climbable")), Set.copyOf(tags.blocksOf("minecraft:fences")),
                Set.copyOf(tags.blocksOf("minecraft:walls")), Set.copyOf(tags.blocksOf("minecraft:fence_gates")));
    }

    /** 지금 태그 표(데이터 팩이 바꾼 것 포함)로 만든 블록 집합. */
    private TagSets tags() {
        TagSets t = tagSets;
        if (t.src != org.domi.furnace.server.item.ItemContext.gameplayTags()) tagSets = t = buildTagSets();
        return t;
    }

    public String nameOf(int stateId) { return registry.nameOf(stateId); }

    /** 바닐라 LiquidBlock/워터로그 블록의 물 FluidState 양. */
    int waterAmount(int stateId) {
        if (stateId < 0) return 0;
        if (stateId < waterAmount.length && waterAmount[stateId] >= 0) return waterAmount[stateId];
        int amount = computeWaterAmount(stateId);
        if (stateId < waterAmount.length) waterAmount[stateId] = (byte) amount;
        return amount;
    }

    private int computeWaterAmount(int stateId) {
        String name = registry.nameOf(stateId);
        switch (name) {
            case "minecraft:bubble_column", "minecraft:kelp", "minecraft:kelp_plant", "minecraft:seagrass", "minecraft:tall_seagrass" -> {
                return 8;
            }
            default -> { }
        }
        String key = registry.canonicalKeyOf(stateId);
        if (key == null) return 0;
        if (name.equals("minecraft:water")) {
            int level = intProp(key, "level");
            return level == 0 || level >= 8 ? 8 : 8 - level;
        }
        return key.contains("waterlogged=true") ? 8 : 0;
    }

    private static int intProp(String key, String prop) {
        int i = key.indexOf(prop + "=");
        if (i < 0) return 0;
        int s = i + prop.length() + 1, e = s;
        while (e < key.length() && Character.isDigit(key.charAt(e))) e++;
        return e > s ? Integer.parseInt(key.substring(s, e)) : 0;
    }

    /** FlowingFluid.getHeight: 위가 같은 액체면 1, 아니면 양/9. 물이 없으면 0. */
    double waterHeight(Blocks b, int x, int y, int z) {
        int amount = waterAmount(b.stateAt(x, y, z));
        if (amount == 0) return 0;
        if (waterAmount(b.stateAt(x, y + 1, z)) > 0) return 1.0;
        return amount / 9.0f;
    }

    /** Entity.updateFluidHeightAndDoFluidPushing(WATER) 의 "닿았는가": 몸 상자(0.001 줄임)와 물 높이가 겹치는가. */
    public boolean inWater(Blocks b, double x, double y, double z, double height) { return inWater(b, x, y, z, WIDTH, height); }

    /** 크기 속성으로 폭이 바뀐 몸. */
    public boolean inWater(Blocks b, double x, double y, double z, double width, double height) {
        double minX = x - width / 2 + 0.001, maxX = x + width / 2 - 0.001;
        double minY = y + 0.001, maxY = y + height - 0.001;
        double minZ = z - width / 2 + 0.001, maxZ = z + width / 2 - 0.001;
        int x0 = floor(minX), x1 = (int) Math.ceil(maxX), y0 = floor(minY), y1 = (int) Math.ceil(maxY), z0 = floor(minZ), z1 = (int) Math.ceil(maxZ);
        for (int bx = x0; bx < x1; bx++)
            for (int by = y0; by < y1; by++)
                for (int bz = z0; bz < z1; bz++) {
                    double h = waterHeight(b, bx, by, bz);
                    if (h > 0 && by + h >= minY) return true;
                }
        return false;
    }

    /** Entity.updateFluidOnEyes: 눈 높이 - 0.11111111 칸의 물 높이가 그 위인가. */
    public boolean eyeInWater(Blocks b, double x, double y, double z, double eyeHeight) {
        double eyeY = y + eyeHeight - 0.11111111f;
        int bx = floor(x), by = floor(eyeY), bz = floor(z);
        double h = waterHeight(b, bx, by, bz);
        return h > 0 && by + h > eyeY;
    }

    /** 눈 위치 블록이 거품 기둥인가(바닐라: 거품 기둥 안에서는 숨이 줄지 않는다). */
    public boolean eyeInBubbleColumn(Blocks b, double x, double y, double z, double eyeHeight) {
        int s = b.stateAt(floor(x), floor(y + eyeHeight), floor(z));
        return s >= 0 && registry.nameOf(s).equals("minecraft:bubble_column");
    }

    /**
     * LivingEntity.onClimbable + FallLocation.blockToFallLocation: 매달린 블록의 낙하 위치 이름, 아니면 null.
     * #climbable 이 아니어도 열린 다락문 바로 아래가 같은 방향 사다리면 매달린다(trapdoorUsableAsLadder, 이름은 ladder).
     */
    public String climbable(Blocks b, double x, double y, double z) {
        int bx = floor(x), by = floor(y), bz = floor(z);
        int s = b.stateAt(bx, by, bz);
        if (s < 0) return null;
        if (tags().climbable.contains(registry.nameOf(s))) return org.domi.furnace.server.entity.LivingEntity.fallLocationOf(s);
        if (org.domi.furnace.server.block.types.TrapDoorBlock.isTrapDoor(s)
                && org.domi.furnace.server.block.types.TrapDoorBlock.usableAsLadder(s, b.stateAt(bx, by - 1, bz))) {
            return org.domi.furnace.server.entity.LivingEntity.fallLocationOf(s);
        }
        return null;
    }

    /** 몸이 거미줄·가루눈·달콤한 열매 덤불 안에 있는가(makeStuckInBlock → 낙하 거리 초기화). */
    public boolean stuckInBlock(Blocks b, double x, double y, double z, double width, double height) {
        int x0 = floor(x - width / 2 + 1e-7), x1 = floor(x + width / 2 - 1e-7);
        int y0 = floor(y + 1e-7), y1 = floor(y + height - 1e-7);
        int z0 = floor(z - width / 2 + 1e-7), z1 = floor(z + width / 2 - 1e-7);
        for (int bx = x0; bx <= x1; bx++)
            for (int by = y0; by <= y1; by++)
                for (int bz = z0; bz <= z1; bz++) {
                    int s = b.stateAt(bx, by, bz);
                    if (s < 0) continue;
                    switch (registry.nameOf(s)) {
                        case "minecraft:cobweb", "minecraft:sweet_berry_bush" -> { return true; }
                        case "minecraft:powder_snow" -> { if (bx == floor(x) && by == floor(y) && bz == floor(z)) return true; }   // 생물은 발 칸이 가루눈일 때만
                        default -> { }
                    }
                }
        return false;
    }

    /**
     * Entity.getOnPosLegacy(= getOnPos(0.2)) 의 블록 이름. 지지 블록 탐색은 발 아래 판(0.6×0.6)에서 충돌 모양이 있는 블록 중
     * 플레이어 중심에 가장 가까운 것(checkSupportingBlock)으로 하고, 울타리·담·울타리 문이면 그 블록, 아니면 그 x·z 의 floor(y-0.2).
     * 청크가 없으면 null.
     */
    public String onPosLegacy(Blocks b, double x, double y, double z, boolean onGround) {
        int s = onPosLegacyState(b, x, y, z, onGround);
        return s < 0 ? null : registry.nameOf(s);
    }

    /** onPosLegacy 의 블록 상태(청크가 없으면 -1). */
    public int onPosLegacyState(Blocks b, double x, double y, double z, boolean onGround) { return onPosLegacyState(b, x, y, z, WIDTH, onGround); }

    public int onPosLegacyState(Blocks b, double x, double y, double z, double width, boolean onGround) {
        int[] p = onPosLegacyPos(b, x, y, z, width, onGround);
        return b.stateAt(p[0], p[1], p[2]);
    }

    /** onPosLegacy 의 블록 좌표 {x,y,z}. */
    public int[] onPosLegacyPos(Blocks b, double x, double y, double z, double width, boolean onGround) {
        int[] support = onGround ? supportingBlock(b, x, y, z, width) : null;
        if (support != null) {
            int s = b.stateAt(support[0], support[1], support[2]);
            String n = s < 0 ? null : registry.nameOf(s);
            TagSets t = tags();
            if (n != null && (t.fences.contains(n) || t.walls.contains(n) || t.fenceGates.contains(n))) return support;
            return new int[] {support[0], floor(y - 0.2), support[2]};
        }
        return new int[] {floor(x), floor(y - 0.2), floor(z)};
    }

    /**
     * Entity.getOnPos(yOffset) 의 블록 좌표 {x,y,z}. 지지 블록이 있으면 그 x·z(yOffset 이 1e-5 이하면 지지 블록 그대로,
     * 울타리(yOffset ≤ 0.5 일 때만)·담·울타리 문이면 지지 블록 그대로, 아니면 y 를 floor(y - yOffset) 로), 없으면 발 위치 기준.
     * getBlockPosBelowThatAffectsMyMovement 는 yOffset 0.500001. 청크가 없어 블록을 모르면 null.
     */
    public int[] onPos(Blocks b, float yOffset, double x, double y, double z, boolean onGround) { return onPos(b, yOffset, x, y, z, WIDTH, onGround); }

    public int[] onPos(Blocks b, float yOffset, double x, double y, double z, double width, boolean onGround) {
        int[] support = onGround ? supportingBlock(b, x, y, z, width) : null;
        if (support == null) return new int[] {floor(x), floor((double) (y - yOffset)), floor(z)};
        if (!(yOffset > 1.0E-5F)) return support;
        int s = b.stateAt(support[0], support[1], support[2]);
        String n = s < 0 ? null : registry.nameOf(s);
        TagSets t = tags();
        boolean keep = n != null && ((yOffset <= 0.5 && t.fences.contains(n)) || t.walls.contains(n) || t.fenceGates.contains(n));
        return keep ? support : new int[] {support[0], floor(y - yOffset), support[2]};
    }

    private int[] supportingBlock(Blocks b, double x, double y, double z, double width) {
        int by = floor(y - 1.0e-6);
        int x0 = floor(x - width / 2), x1 = floor(x + width / 2 - 1e-7);
        int z0 = floor(z - width / 2), z1 = floor(z + width / 2 - 1e-7);
        BlockAttrs attrs = BlockAttrs.get();
        int[] best = null;
        double bestDist = Double.MAX_VALUE;
        for (int bx = x0; bx <= x1; bx++)
            for (int bz = z0; bz <= z1; bz++) {
                int s = b.stateAt(bx, by, bz);
                if (s < 0 || attrs.collisionEmpty(s)) continue;
                double dx = bx + 0.5 - x, dy = by + 0.5 - y, dz = bz + 0.5 - z;
                double d = dx * dx + dy * dy + dz * dz;
                if (d < bestDist) {
                    bestDist = d;
                    best = new int[]{bx, by, bz};
                }
            }
        return best;
    }

    /** 이전 위치에서 새 위치까지 수직 경로(새 x·z 기준)에 물이 있는가 — Entity.move 의 낙하 중 물 레이캐스트 근사. */
    public boolean waterOnPath(Blocks b, double x, double fromY, double toY, double z) {
        int bx = floor(x), bz = floor(z);
        int lo = floor(Math.min(fromY, toY)), hi = floor(Math.max(fromY, toY));
        for (int by = lo; by <= hi; by++) if (waterAmount(b.stateAt(bx, by, bz)) > 0) return true;
        return false;
    }

    private static int floor(double v) { return (int) Math.floor(v); }
}
