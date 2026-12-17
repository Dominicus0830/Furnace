package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 구성 요소 패치 map(2026-12-17) — shim 쪽. {@link PatchShellTest} 가 전체 껍데기 로더에 올려 부른다. Paper 몸통 get·forget·split·Builder(set·remove·copy·build)가
 * 손 패치의 map 보기로 돌고, 만든 패치가 손 패치의 저장 꼴(set·removed)로 돌아오는지 본다(Paper 몸통은 껍데기에만 있어 서술자로 부른다).
 */
public final class ShimPatchProbe {
    private ShimPatchProbe() {}

    private static Object call(Object self, String owner, String name, Class<?> ret, Class<?>[] types, Object... args) throws Throwable {
        Class<?> c = Class.forName(owner, true, ShimPatchProbe.class.getClassLoader());
        var h = MethodHandles.publicLookup().findVirtual(c, name, MethodType.methodType(ret, types));
        Object[] all = new Object[args.length + 1];
        all[0] = self;
        System.arraycopy(args, 0, all, 1, args.length);
        return h.invokeWithArguments(all);
    }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    @SuppressWarnings("unchecked")
    public static List<String> run() throws Throwable {
        FurnaceTestServer server = FurnaceTestServer.start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            String patchName = "net.minecraft.core.component.DataComponentPatch";
            String builderName = patchName + "$Builder";
            Class<?> patchClass = Class.forName(patchName, true, ShimPatchProbe.class.getClassLoader());
            Object builder = MethodHandles.publicLookup().findStatic(patchClass, "builder", MethodType.methodType(Class.forName(builderName))).invoke();
            DataComponentType<Integer> damage = (DataComponentType<Integer>) DataComponents.DAMAGE;
            DataComponentType<?> repair = DataComponents.REPAIR_COST;
            call(builder, builderName, "set", Class.forName(builderName), new Class<?>[] {DataComponentType.class, Object.class}, damage, 7);
            call(builder, builderName, "remove", Class.forName(builderName), new Class<?>[] {DataComponentType.class}, repair);
            check(out, "builder isSet", true, call(builder, builderName, "isSet", boolean.class, new Class<?>[] {DataComponentType.class}, damage));
            DataComponentPatch patch = (DataComponentPatch) call(builder, builderName, "build", patchClass, new Class<?>[] {});
            check(out, "built set", java.util.Map.of("minecraft:damage", "7"), patch.furnaceSet());
            check(out, "built removed", java.util.Set.of("minecraft:repair_cost"), patch.furnaceRemoved());
            check(out, "size", 2, patch.size());
            check(out, "get set", Optional.of(7), call(patch, patchName, "get", Optional.class, new Class<?>[] {DataComponentType.class}, damage));
            check(out, "get removed", Optional.empty(), call(patch, patchName, "get", Optional.class, new Class<?>[] {DataComponentType.class}, repair));
            check(out, "get absent", null, call(patch, patchName, "get", Optional.class, new Class<?>[] {DataComponentType.class}, DataComponents.CUSTOM_NAME));
            // forget: 지움 항목만 걸러 낸다(바닐라: 술어가 참인 종류를 뺀다)
            DataComponentPatch forgotten = (DataComponentPatch) call(patch, patchName, "forget", patchClass, new Class<?>[] {java.util.function.Predicate.class},
                    (java.util.function.Predicate<DataComponentType<?>>) t -> t == repair);
            check(out, "forget set", java.util.Map.of("minecraft:damage", "7"), forgotten.furnaceSet());
            check(out, "forget removed", java.util.Set.of(), forgotten.furnaceRemoved());
            // split: 더한 것은 지도로, 지운 것은 집합으로
            Object split = call(patch, patchName, "split", Class.forName(patchName + "$SplitResult"), new Class<?>[] {});
            Object added = split.getClass().getMethod("added").invoke(split);
            Object removed = split.getClass().getMethod("removed").invoke(split);
            check(out, "split removed", java.util.Set.of(repair), removed);
            check(out, "split added damage", 7, ((net.minecraft.core.component.DataComponentMap) added).get(damage));
            // Builder#copy 로 다른 패치를 이어 받고 build 하면 같은 패치
            Object builder2 = MethodHandles.publicLookup().findStatic(patchClass, "builder", MethodType.methodType(Class.forName(builderName))).invoke();
            call(builder2, builderName, "copy", void.class, new Class<?>[] {patchClass}, patch);
            DataComponentPatch copy = (DataComponentPatch) call(builder2, builderName, "build", patchClass, new Class<?>[] {});
            check(out, "copy equals", patch, copy);
            // 염료 byColor: 바닐라 Items 의 <색>_dye
            check(out, "dye byColor", "minecraft:red_dye", net.minecraft.world.item.DyeItem.byColor(net.minecraft.world.item.DyeColor.RED).furnaceKey());
            check(out, "empty build", DataComponentPatch.EMPTY.size(), 0);
        } finally {
            server.close();
        }
        return out;
    }
}
