package org.domi.furnace.compat.nms;

import java.util.function.Function;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.HolderSet;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.FrogVariant;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.level.biome.Biome;
import org.domi.furnace.api.Furnace;

/**
 * 고양이·개구리 무늬 레지스트리 shim(엔티티 데이터 설계 D4)과 그림 종류 레지스트리 shim({@link #paintings()})}·{@link #paintings()}). 번호 순서는 서버 내장 레지스트리 목록({@code builtIn("minecraft:cat_variant")} 11개,
 * {@code builtIn("minecraft:frog_variant")} 3개)이고, 그림 위치는 바닐라 1.20.1 bootstrap 과 같은 꼴(고양이 {@code textures/entity/cat/<이름>.png},
 * 개구리 {@code textures/entity/frog/<이름>_frog.png}). 기본값 없는 레지스트리다(바닐라 registerSimple).
 */
public final class NmsVariants {

    private NmsVariants() {}

    private static volatile NmsMappedRegistry<CatVariant> cats;
    private static volatile NmsMappedRegistry<FrogVariant> frogs;

    public static Registry<CatVariant> cats() {
        var r = cats;
        if (r == null) {
            synchronized (NmsVariants.class) {
                if ((r = cats) == null) cats = r = build(Registries.CAT_VARIANT, "minecraft:cat_variant",
                        p -> new CatVariant(new ResourceLocation("textures/entity/cat/" + p + ".png")));
            }
        }
        return r;
    }

    /** 개구리 무늬는 1.20.1 에서 상수가 곧 값이다 — 레지스트리에는 그 객체를 넣는다. */
    private static FrogVariant frog(String name) {
        return switch (name) {
            case "temperate" -> FrogVariant.TEMPERATE;
            case "warm" -> FrogVariant.WARM;
            case "cold" -> FrogVariant.COLD;
            default -> new FrogVariant(new ResourceLocation("textures/entity/frog/" + name + "_frog.png"));
        };
    }

    public static Registry<FrogVariant> frogs() {
        var r = frogs;
        if (r == null) {
            synchronized (NmsVariants.class) {
                if ((r = frogs) == null) frogs = r = build(Registries.FROG_VARIANT, "minecraft:frog_variant",
                        NmsVariants::frog);
            }
        }
        return r;
    }

    private static volatile NmsDefaultedRegistry<PaintingVariant> paintings;

    /** 그림 종류 레지스트리. 크기는 서버 정의({@code paintingVariant}, 블록 단위)를 1.20.1 의 픽셀 단위로 바꾼 것. 기본값은 바닐라처럼 minecraft:kebab. */
    public static DefaultedRegistry<PaintingVariant> paintings() {
        var r = paintings;
        if (r == null) {
            synchronized (NmsVariants.class) {
                if ((r = paintings) == null) {
                    r = new NmsDefaultedRegistry<>(Registries.PAINTING_VARIANT, new ResourceLocation("kebab"));
                    r.fillOnFirstRead(reg -> {
                        var regs = Furnace.server().gameRegistries();
                        var ids = regs.builtIn("minecraft:painting_variant");
                        if (ids.isEmpty()) throw new IllegalStateException("the server did not provide the painting_variant registry list");
                        for (String id : ids) {
                            var d = regs.paintingVariant(id).orElseThrow(() -> new IllegalStateException("the server has no definition for painting variant " + id));
                            reg.add(new ResourceLocation(id), new PaintingVariant(d.width() * 16, d.height() * 16));
                        }
                    });
                    paintings = r;
                }
            }
        }
        return r;
    }

    private static <T> NmsMappedRegistry<T> build(ResourceKey<? extends Registry<T>> key, String name, Function<String, T> make) {
        NmsMappedRegistry<T> r = new NmsMappedRegistry<>(key);
        // 값은 처음 읽을 때 — 값 클래스의 초기화가 BuiltInRegistries 필드를 읽어도 비어 있지 않게
        r.fillOnFirstRead(reg -> {
            var ids = Furnace.server().gameRegistries().builtIn(name);
            if (ids.isEmpty()) throw new IllegalStateException("the server did not provide the " + name + " registry list");
            for (String id : ids) reg.add(new ResourceLocation(id), make.apply(id.substring(id.indexOf(':') + 1)));
        });
        return r;
    }

    /** 손잡이 → 레지스트리 이름. 바닐라 holderRegistry 코덱처럼 등록되지 않은 값이면 IllegalArgumentException. */
    public static <T> String name(Registry<T> registry, Holder<T> holder, String at) {
        return holder.unwrapKey().filter(k -> registry.containsKey(k)).or(() -> registry.getResourceKey(holder.value()))
                .map(k -> k.location().toString())
                .orElseThrow(() -> new IllegalArgumentException(at + ": can't find id for '" + holder.value() + "' in registry " + registry.key()));
    }

    /** 레지스트리 이름 → 등록된 손잡이(없는 이름이면 IllegalArgumentException). */
    public static <T> Holder<T> holder(Registry<T> registry, String name, String at) {
        return registry.getHolder(ResourceKey.create(registry.key(), new ResourceLocation(name))).<Holder<T>>map(h -> h)
                .orElseThrow(() -> new IllegalArgumentException(at + ": no " + name + " in registry " + registry.key()));
    }
}
