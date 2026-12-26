// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// painting_variant 1.21.4 의 50 종. 크기는 데이터 값.
package org.bukkit;

import com.google.common.base.Preconditions; // api-copy:import
import com.google.common.collect.Lists; // api-copy:import
import io.papermc.paper.registry.RegistryAccess; // api-copy:import
import io.papermc.paper.registry.RegistryBuilderFactory; // api-copy:import
import io.papermc.paper.registry.RegistryKey; // api-copy:import
import io.papermc.paper.registry.data.InlinedRegistryBuilderProvider; // api-copy:import
import io.papermc.paper.registry.data.PaintingVariantRegistryEntry; // api-copy:import
import java.util.Locale; // api-copy:import
import java.util.function.Consumer; // api-copy:import
import org.bukkit.util.OldEnum; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jetbrains.annotations.NotNull; // api-copy:import
import org.jetbrains.annotations.Nullable; // api-copy:import
public interface Art extends org.bukkit.util.OldEnum<Art>, org.bukkit.Keyed {

    Art KEBAB = org.bukkit.craftbukkit.CraftArt.create("kebab");
    Art AZTEC = org.bukkit.craftbukkit.CraftArt.create("aztec");
    Art ALBAN = org.bukkit.craftbukkit.CraftArt.create("alban");
    Art AZTEC2 = org.bukkit.craftbukkit.CraftArt.create("aztec2");
    Art BOMB = org.bukkit.craftbukkit.CraftArt.create("bomb");
    Art PLANT = org.bukkit.craftbukkit.CraftArt.create("plant");
    Art WASTELAND = org.bukkit.craftbukkit.CraftArt.create("wasteland");
    Art POOL = org.bukkit.craftbukkit.CraftArt.create("pool");
    Art COURBET = org.bukkit.craftbukkit.CraftArt.create("courbet");
    Art SEA = org.bukkit.craftbukkit.CraftArt.create("sea");
    Art SUNSET = org.bukkit.craftbukkit.CraftArt.create("sunset");
    Art CREEBET = org.bukkit.craftbukkit.CraftArt.create("creebet");
    Art WANDERER = org.bukkit.craftbukkit.CraftArt.create("wanderer");
    Art GRAHAM = org.bukkit.craftbukkit.CraftArt.create("graham");
    Art MATCH = org.bukkit.craftbukkit.CraftArt.create("match");
    Art BUST = org.bukkit.craftbukkit.CraftArt.create("bust");
    Art STAGE = org.bukkit.craftbukkit.CraftArt.create("stage");
    Art VOID = org.bukkit.craftbukkit.CraftArt.create("void");
    Art SKULL_AND_ROSES = org.bukkit.craftbukkit.CraftArt.create("skull_and_roses");
    Art WITHER = org.bukkit.craftbukkit.CraftArt.create("wither");
    Art FIGHTERS = org.bukkit.craftbukkit.CraftArt.create("fighters");
    Art POINTER = org.bukkit.craftbukkit.CraftArt.create("pointer");
    Art PIGSCENE = org.bukkit.craftbukkit.CraftArt.create("pigscene");
    Art BURNING_SKULL = org.bukkit.craftbukkit.CraftArt.create("burning_skull");
    Art SKELETON = org.bukkit.craftbukkit.CraftArt.create("skeleton");
    Art DONKEY_KONG = org.bukkit.craftbukkit.CraftArt.create("donkey_kong");
    Art EARTH = org.bukkit.craftbukkit.CraftArt.create("earth");
    Art WIND = org.bukkit.craftbukkit.CraftArt.create("wind");
    Art WATER = org.bukkit.craftbukkit.CraftArt.create("water");
    Art FIRE = org.bukkit.craftbukkit.CraftArt.create("fire");
    Art BAROQUE = org.bukkit.craftbukkit.CraftArt.create("baroque");
    Art HUMBLE = org.bukkit.craftbukkit.CraftArt.create("humble");
    Art MEDITATIVE = org.bukkit.craftbukkit.CraftArt.create("meditative");
    Art PRAIRIE_RIDE = org.bukkit.craftbukkit.CraftArt.create("prairie_ride");
    Art UNPACKED = org.bukkit.craftbukkit.CraftArt.create("unpacked");
    Art BACKYARD = org.bukkit.craftbukkit.CraftArt.create("backyard");
    Art BOUQUET = org.bukkit.craftbukkit.CraftArt.create("bouquet");
    Art CAVEBIRD = org.bukkit.craftbukkit.CraftArt.create("cavebird");
    Art CHANGING = org.bukkit.craftbukkit.CraftArt.create("changing");
    Art COTAN = org.bukkit.craftbukkit.CraftArt.create("cotan");
    Art ENDBOSS = org.bukkit.craftbukkit.CraftArt.create("endboss");
    Art FERN = org.bukkit.craftbukkit.CraftArt.create("fern");
    Art FINDING = org.bukkit.craftbukkit.CraftArt.create("finding");
    Art LOWMIST = org.bukkit.craftbukkit.CraftArt.create("lowmist");
    Art ORB = org.bukkit.craftbukkit.CraftArt.create("orb");
    Art OWLEMONS = org.bukkit.craftbukkit.CraftArt.create("owlemons");
    Art PASSAGE = org.bukkit.craftbukkit.CraftArt.create("passage");
    Art POND = org.bukkit.craftbukkit.CraftArt.create("pond");
    Art SUNFLOWERS = org.bukkit.craftbukkit.CraftArt.create("sunflowers");
    Art TIDES = org.bukkit.craftbukkit.CraftArt.create("tides");

    /** 이름(상수 이름)으로 찾는다. 없으면 IllegalArgumentException, null 은 NullPointerException(열거형과 같다). */
    static Art valueOf(String name) { return org.bukkit.craftbukkit.CraftArt.valueOf(name); }

    /** 선언 순서의 새 배열. */
    static Art[] values() { return org.bukkit.craftbukkit.CraftArt.values(); }

    /** 가로 블록 수. */
    int getBlockWidth();

    /** 세로 블록 수. */
    int getBlockHeight();

    /** @deprecated 옛 번호(Paper 처럼 선언 순서). */
    @Deprecated
    int getId();

    default net.kyori.adventure.key.Key key() { return getKey(); }

    /** 그림 파일 이름(painting_variant 의 asset_id). */
    net.kyori.adventure.key.Key assetId();

    /** 제목(painting_variant 의 title). 없으면 null. */
    net.kyori.adventure.text.Component title();

    /** 작가(painting_variant 의 author). 없으면 null. */
    net.kyori.adventure.text.Component author();

    /** @deprecated 옛 번호로 찾기(없으면 null). */
    @Deprecated
    static Art getById(int id) {
        Art[] all = values();
        return id >= 0 && id < all.length ? all[id] : null;
    }

    /** 이름으로 찾기(대소문자·밑줄 무시, 없으면 null). */
    static Art getByName(String name) {
        if (name == null) throw new IllegalArgumentException("Name cannot be null");
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.CraftArt.byName(name);
    }

    /**
     * Create an inlined painting variant.
     *
     * @param value a consumer for the builder factory
     * @return the created painting variant
     */
    @ApiStatus.Experimental
    static @NotNull Art create(final @NotNull Consumer<RegistryBuilderFactory<Art, ? extends PaintingVariantRegistryEntry.Builder>> value) {
        return InlinedRegistryBuilderProvider.instance().createPaintingVariant(value);
    }
}
