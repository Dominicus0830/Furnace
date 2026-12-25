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
        Registry<?> r = BuiltInRegistries.REGISTRY.getValue(ResourceLocation.parse(registry));
        return r == null ? "-" : lines(r);
    }

    /** 아이템마다 기본 컴포넌트의 저장 꼴 SNBT 줄 "아이템 컴포넌트 SNBT"(코덱 없는 종류는 뺀다, 쓰기 실패는 "!error"). */
    public static String components() {
        var ops = net.minecraft.resources.RegistryOps.create(net.minecraft.nbt.NbtOps.INSTANCE,
                net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        StringBuilder sb = new StringBuilder();
        for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
            for (net.minecraft.core.component.TypedDataComponent<?> c : item.components()) line(sb, item, c, ops);
        }
        return sb.toString();
    }

    private static <T> void line(StringBuilder sb, net.minecraft.world.item.Item item, net.minecraft.core.component.TypedDataComponent<T> c,
                                 com.mojang.serialization.DynamicOps<net.minecraft.nbt.Tag> ops) {
        var codec = c.type().codec();
        if (codec == null) return;
        String v = codec.encodeStart(ops, c.value()).result().map(Object::toString).orElse("!error");
        sb.append(BuiltInRegistries.ITEM.getKey(item)).append(' ').append(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(c.type())).append(' ').append(v).append('\n');
    }

    /** 아이템 스택 저장 꼴(ItemStack.save·saveOptional) 줄: 돌, 손상·수리 비용 단 다이아몬드 검, 최대 묶음 수를 지운 철 곡괭이, 빈 스택. */
    public static String stacks() {
        var provider = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        StringBuilder sb = new StringBuilder();
        for (net.minecraft.world.item.ItemStack s : sampleStacks()) sb.append(s.saveOptional(provider)).append('\n');
        return sb.toString();
    }

    /** SNBT 줄마다 ItemStack.parseOptional → saveOptional(되읽기). */
    public static String reparse(String lines) throws Exception {
        var provider = net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        StringBuilder sb = new StringBuilder();
        for (String l : lines.split("\n")) {
            if (l.isBlank()) continue;
            var tag = net.minecraft.nbt.TagParser.parseTag(l);
            sb.append(net.minecraft.world.item.ItemStack.parseOptional(provider, tag).saveOptional(provider)).append('\n');
        }
        return sb.toString();
    }

    static java.util.List<net.minecraft.world.item.ItemStack> sampleStacks() {
        var stone = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 32);
        var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
        sword.set(net.minecraft.core.component.DataComponents.DAMAGE, 5);
        sword.set(net.minecraft.core.component.DataComponents.REPAIR_COST, 3);
        var pick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
        pick.remove(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE);
        return java.util.List.of(stone, sword, pick, net.minecraft.world.item.ItemStack.EMPTY);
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
