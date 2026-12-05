package furnaceo3;

import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;

/** 레지스트리 정답기의 바닐라 쪽(시험 자원 — 바닐라 jar 에 대고 컴파일). 몸통은 shim 쪽 ShimRegistryProbe.dump 와 같은 꼴이다. */
public final class VanillaRegistryProbe {
    private VanillaRegistryProbe() {}

    public static void init() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** 번호 순서로 "번호 이름 값클래스" 줄. 없는 레지스트리면 "-". */
    public static String dump(String registry) {
        Registry<?> r = BuiltInRegistries.REGISTRY.get(ResourceLocation.parse(registry));
        return r == null ? "-" : lines(r);
    }

    static <T> String lines(Registry<T> r) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.size(); i++) {
            T v = r.byId(i);
            sb.append(i).append(' ').append(r.getKey(v)).append(' ').append(v == null ? "null" : v.getClass().getName()).append('\n');
        }
        return sb.toString();
    }
}
