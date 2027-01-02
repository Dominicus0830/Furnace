// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// painting_variant 1.21.4 의 51 종. 크기는 데이터 값.
package org.bukkit;

public interface Art extends org.bukkit.util.OldEnum<Art>, org.bukkit.Keyed {

    Art ALBAN = org.bukkit.craftbukkit.CraftArt.create("alban");
    Art AZTEC = org.bukkit.craftbukkit.CraftArt.create("aztec");
    Art AZTEC2 = org.bukkit.craftbukkit.CraftArt.create("aztec2");
    Art BACKYARD = org.bukkit.craftbukkit.CraftArt.create("backyard");
    Art BAROQUE = org.bukkit.craftbukkit.CraftArt.create("baroque");
    Art BOMB = org.bukkit.craftbukkit.CraftArt.create("bomb");
    Art BOUQUET = org.bukkit.craftbukkit.CraftArt.create("bouquet");
    Art BURNING_SKULL = org.bukkit.craftbukkit.CraftArt.create("burning_skull");
    Art BUST = org.bukkit.craftbukkit.CraftArt.create("bust");
    Art CAVEBIRD = org.bukkit.craftbukkit.CraftArt.create("cavebird");
    Art CHANGING = org.bukkit.craftbukkit.CraftArt.create("changing");
    Art COTAN = org.bukkit.craftbukkit.CraftArt.create("cotan");
    Art COURBET = org.bukkit.craftbukkit.CraftArt.create("courbet");
    Art CREEBET = org.bukkit.craftbukkit.CraftArt.create("creebet");
    Art DENNIS = org.bukkit.craftbukkit.CraftArt.create("dennis");
    Art DONKEY_KONG = org.bukkit.craftbukkit.CraftArt.create("donkey_kong");
    Art EARTH = org.bukkit.craftbukkit.CraftArt.create("earth");
    Art ENDBOSS = org.bukkit.craftbukkit.CraftArt.create("endboss");
    Art FERN = org.bukkit.craftbukkit.CraftArt.create("fern");
    Art FIGHTERS = org.bukkit.craftbukkit.CraftArt.create("fighters");
    Art FINDING = org.bukkit.craftbukkit.CraftArt.create("finding");
    Art FIRE = org.bukkit.craftbukkit.CraftArt.create("fire");
    Art GRAHAM = org.bukkit.craftbukkit.CraftArt.create("graham");
    Art HUMBLE = org.bukkit.craftbukkit.CraftArt.create("humble");
    Art KEBAB = org.bukkit.craftbukkit.CraftArt.create("kebab");
    Art LOWMIST = org.bukkit.craftbukkit.CraftArt.create("lowmist");
    Art MATCH = org.bukkit.craftbukkit.CraftArt.create("match");
    Art MEDITATIVE = org.bukkit.craftbukkit.CraftArt.create("meditative");
    Art ORB = org.bukkit.craftbukkit.CraftArt.create("orb");
    Art OWLEMONS = org.bukkit.craftbukkit.CraftArt.create("owlemons");
    Art PASSAGE = org.bukkit.craftbukkit.CraftArt.create("passage");
    Art PIGSCENE = org.bukkit.craftbukkit.CraftArt.create("pigscene");
    Art PLANT = org.bukkit.craftbukkit.CraftArt.create("plant");
    Art POINTER = org.bukkit.craftbukkit.CraftArt.create("pointer");
    Art POND = org.bukkit.craftbukkit.CraftArt.create("pond");
    Art POOL = org.bukkit.craftbukkit.CraftArt.create("pool");
    Art PRAIRIE_RIDE = org.bukkit.craftbukkit.CraftArt.create("prairie_ride");
    Art SEA = org.bukkit.craftbukkit.CraftArt.create("sea");
    Art SKELETON = org.bukkit.craftbukkit.CraftArt.create("skeleton");
    Art SKULL_AND_ROSES = org.bukkit.craftbukkit.CraftArt.create("skull_and_roses");
    Art STAGE = org.bukkit.craftbukkit.CraftArt.create("stage");
    Art SUNFLOWERS = org.bukkit.craftbukkit.CraftArt.create("sunflowers");
    Art SUNSET = org.bukkit.craftbukkit.CraftArt.create("sunset");
    Art TIDES = org.bukkit.craftbukkit.CraftArt.create("tides");
    Art UNPACKED = org.bukkit.craftbukkit.CraftArt.create("unpacked");
    Art VOID = org.bukkit.craftbukkit.CraftArt.create("void");
    Art WANDERER = org.bukkit.craftbukkit.CraftArt.create("wanderer");
    Art WASTELAND = org.bukkit.craftbukkit.CraftArt.create("wasteland");
    Art WATER = org.bukkit.craftbukkit.CraftArt.create("water");
    Art WIND = org.bukkit.craftbukkit.CraftArt.create("wind");
    Art WITHER = org.bukkit.craftbukkit.CraftArt.create("wither");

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
}
