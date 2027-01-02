package org.domi.furnace.compat.nms;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import org.domi.furnace.api.world.World;

/**
 * furnace.yml {@code world-generation.flat-bedrock} 을 플러그인이 직접 돌리는 땅 만들기에도 적용한다. 들쭉날쭉한 기반암은 칸마다 난수를 확률과 견주므로,
 * 그 이름의 난수를 한 값으로 고정하면 서버 생성기({@code SurfaceSystem})와 같은 평평한 층이 된다. 노이즈 설정 자체는 플러그인에게 바닐라 그대로 보인다.
 */
public final class FlatBedrock implements PositionalRandomFactory {

    /** 바닥: 확률(1 미만)을 늘 넘어 거짓 — 맨 아래 한 층만 남는다. 천장: 규칙이 뒤집혀 있어 늘 참 — 맨 위 한 층만 남는다. */
    private static final FlatBedrock FLOOR = new FlatBedrock(1.0F), ROOF = new FlatBedrock(0.0F);

    private final RandomSource same;

    private FlatBedrock(float value) {
        this.same = new LegacyRandomSource(0L) {
            @Override
            public float nextFloat() { return value; }
        };
    }

    /** 그 월드가 평평한 기반암이고 name 이 기반암 층의 난수면 고정한 공장, 아니면 null. */
    public static PositionalRandomFactory of(World world, ResourceLocation name) {
        if (world == null || !name.getNamespace().equals("minecraft")) return null;
        FlatBedrock f = switch (name.getPath()) {
            case "bedrock_floor" -> FLOOR;
            case "bedrock_roof" -> ROOF;
            default -> null;
        };
        if (f == null) return null;
        var settings = world.settings();
        return settings != null && settings.getBoolean("world-generation.flat-bedrock") ? f : null;
    }

    public RandomSource at(int x, int y, int z) { return same; }

    public RandomSource fromHashOf(String name) { return same; }

    public RandomSource fromSeed(long seed) { return same; }

    public void parityConfigString(StringBuilder info) { info.append("flat bedrock"); }
}
