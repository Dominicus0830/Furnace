package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.enchantment.Enchantment;
import org.domi.furnace.api.Furnace;

/**
 * 마법 부여 레지스트리 shim(데이터 팩 레지스트리 {@code minecraft:enchantment}). 번호 순서는 서버가 클라에 보내는 순서({@code entries}),
 * 값은 이름만 든 {@link Enchantment} — 정의(최대 레벨·비용·붙는 아이템 등)는 값이 처음 읽힐 때 서버 정의({@code enchantment})에서 짓는다.
 * 서버·항목 목록이 바뀌면 다시 만든다({@link NmsVariants#wolves()} 와 같은 방식).
 */
public final class NmsEnchantments {

    private NmsEnchantments() {}

    private record Synced(Furnace server, List<String> ids, NmsMappedRegistry<Enchantment> registry) {}

    private static volatile Synced cache;

    public static Registry<Enchantment> registry() {
        Furnace server = Furnace.server();
        var ids = server.gameRegistries().entries("minecraft:enchantment");
        var c = cache;
        if (c != null && c.server() == server && c.ids().equals(ids)) return c.registry();
        synchronized (NmsEnchantments.class) {
            c = cache;
            if (c != null && c.server() == server && c.ids().equals(ids)) return c.registry();
            NmsMappedRegistry<Enchantment> r = new NmsMappedRegistry<>(Registries.ENCHANTMENT);
            for (String id : ids) {
                ResourceLocation rl = ResourceLocation.parse(id);
                r.add(rl, new Enchantment(rl));
            }
            cache = new Synced(server, ids, r);
            return r;
        }
    }

    /** 이름의 손잡이: 서버 레지스트리에 있으면 그 손잡이(바닐라처럼 같은 객체), 없으면(서버 없음·모르는 이름) 이름만 든 묶이는 손잡이. */
    public static Holder<Enchantment> holder(String id) {
        ResourceLocation rl = ResourceLocation.parse(id);
        if (Furnace.serverOrNull() != null) {
            var h = registry().get(rl);
            if (h.isPresent()) return h.get();
        }
        return new Holder.Reference<>(ResourceKey.create(Registries.ENCHANTMENT, rl), new Enchantment(rl));
    }

    /**
     * 서버 정의의 묶음 문자열(태그 "#id" 하나 또는 id 목록) → HolderSet. 바닐라 코덱을 거친 꼴이라 태그면 이름 묶음, 아니면 그 레지스트리의 손잡이 목록.
     * 레지스트리에 없는 id 는 바닐라라면 정의를 읽을 때 거부되므로 오지 않는다고 본다(가정) — 오면 그 id 만 뺀다.
     */
    public static <T> HolderSet<T> holderSet(Registry<T> registry, ResourceKey<? extends Registry<T>> key, List<String> set) {
        if (set.size() == 1 && set.get(0).startsWith("#")) {
            return NmsMappedRegistry.tagForRegistration(registry, TagKey.create(key, ResourceLocation.parse(set.get(0).substring(1))));
        }
        List<Holder<T>> out = new ArrayList<>(set.size());
        for (String id : set) registry.get(ResourceLocation.parse(id)).ifPresent(out::add);
        return HolderSet.direct(out);
    }

    private static volatile com.mojang.serialization.Codec<net.minecraft.core.component.DataComponentMap> effectsCodec;

    /**
     * 바닐라 {@code EnchantmentEffectComponents.CODEC}(껍데기 jar 의 Paper 몸통). 인터페이스 정적 필드라 ref 틀로 이름을 못 쓰므로 한 번 반사로 읽는다.
     */
    @SuppressWarnings("unchecked")
    public static com.mojang.serialization.Codec<net.minecraft.core.component.DataComponentMap> effectsCodec() {
        var c = effectsCodec;
        if (c != null) return c;
        try {
            c = (com.mojang.serialization.Codec<net.minecraft.core.component.DataComponentMap>) Class.forName(
                    "net.minecraft.world.item.enchantment.EnchantmentEffectComponents", true, NmsEnchantments.class.getClassLoader())
                    .getField("CODEC").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("enchantment effect codec is not in the shell jar", e);
        }
        effectsCodec = c;
        return c;
    }
}
