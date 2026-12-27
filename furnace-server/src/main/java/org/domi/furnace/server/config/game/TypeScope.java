// furnace.yml 의 종류별 칸(by-mob·by-item·by-block·by-category): 어떤 이름들이 올 수 있고 값 배열이 어떤 번호로 놓이는지.
package org.domi.furnace.server.config.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.RandomTickRates;
import org.domi.furnace.server.entity.EntityType;
import org.domi.furnace.server.entity.spawn.EntityMeta;
import org.domi.furnace.server.entity.spawn.MobCategory;
import org.domi.furnace.server.item.ItemContext;

public enum TypeScope {
    /** 엔티티 종류(레지스트리 번호). "#monster" 처럼 몹 묶음으로도 고를 수 있다. */
    MOB("by-mob") {
        @Override String nameOf(int id) { return EntityType.registryName(id); }
        @Override String groupOf(int id) { return EntityMeta.category(EntityType.registryName(id)).key(); }
        @Override List<String> groups() { return categories(); }
    },
    /** 아이템(레지스트리 번호). */
    ITEM("by-item") {
        @Override String nameOf(int id) { return id < ItemContext.size("minecraft:item") ? ItemContext.name("minecraft:item", id) : null; }
    },
    /** 블록(상태가 아니라 블록 번호). */
    BLOCK("by-block") {
        @Override String nameOf(int id) { return id < B.BLOCKS.blockCount() ? B.BLOCKS.name(id) : null; }
    },
    /** 자라는 식물 블록만(growth). */
    PLANT("by-block") {
        @Override String nameOf(int id) { return at(RandomTickRates.plants(), id); }
    },
    /** 자라는 것 말고 저절로 바뀌는 블록만(block-changes). */
    CHANGING("by-block") {
        @Override String nameOf(int id) { return at(RandomTickRates.changes(), id); }
    },
    /** 몹 묶음(MobCategory 순번). */
    CATEGORY("by-category") {
        @Override String nameOf(int id) { return id < MobCategory.values().length ? MobCategory.values()[id].key() : null; }
    };

    private final String section;

    TypeScope(String section) { this.section = section; }

    /** 묶음 안의 칸 이름. */
    public String section() { return section; }

    /** 번호의 이름, 끝을 넘으면 null. 번호는 0 부터 빈틈없이 이어진다. */
    abstract String nameOf(int id);

    /** 그 번호가 드는 묶음("#이름" 으로 고른다), 없으면 null. */
    String groupOf(int id) { return null; }

    List<String> groups() { return List.of(); }

    private static String at(List<String> names, int id) { return id < names.size() ? names.get(id) : null; }

    private static List<String> categories() {
        List<String> l = new ArrayList<>();
        for (MobCategory c : MobCategory.values()) l.add(c.key());
        return l;
    }

    /** 모든 이름(번호 순). */
    public List<String> names() {
        List<String> out = new ArrayList<>();
        for (int i = 0; ; i++) {
            String n = nameOf(i);
            if (n == null) return out;
            out.add(n);
        }
    }

    private volatile Map<String, Integer> ids;

    /** 정확한 이름의 번호, 없으면 -1. minecraft: 는 생략할 수 있다. */
    public int idOf(String name) {
        Map<String, Integer> m = ids;
        if (m == null) {
            m = new HashMap<>();
            List<String> all = names();
            for (int i = 0; i < all.size(); i++) m.putIfAbsent(all.get(i), i);
            ids = m;
        }
        Integer id = m.get(name);
        if (id == null) id = m.get(Selector.type(this, name).text());
        return id == null ? -1 : id;
    }

    /** 칸 이름인가(어느 묶음의 것이든). */
    static boolean isSection(String name) {
        for (TypeScope s : values()) if (s.section.equals(name)) return true;
        return false;
    }
}
