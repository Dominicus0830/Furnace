// 아이템 코덱이 쓰는 레지스트리(이름 ↔ 숫자 id). 서버 시작 때 데이터 팩 매니저가 설치한다(바닐라 RegistryAccess 대응).
package org.domi.furnace.server.item;

import org.domi.furnace.api.GameVersion;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;

@VanillaPort("net.minecraft.core.RegistryAccess")
public final class ItemContext {
    private ItemContext() {}

    private static volatile TagRegistries regs;
    private static final Map<String, List<ResourceId>> names = new ConcurrentHashMap<>();

    public static void install(TagRegistries r) {
        regs = r;
        names.clear();
        props = new ItemProps.Props[0];
    }

    /** 아이템 번호 → 종류 값(ItemProps). 설치 때마다 새로 만든다. 칸마다 도는 곳(깔때기·인벤토리·스택 만들기)이 이름을 거치지 않게. */
    private static volatile ItemProps.Props[] props = new ItemProps.Props[0];

    static ItemProps.Props[] propsTable() {
        ItemProps.Props[] t = props;
        TagRegistries r = regs;
        if (t.length == 0 && r != null) {
            List<ResourceId> l = r.names("minecraft:item");
            t = new ItemProps.Props[l.size()];
            for (int i = 0; i < t.length; i++) t[i] = ItemProps.of(l.get(i).toString());
            if (r == regs) props = t;   // 그 사이 다시 깔렸으면 다음에 만든다
        }
        return t;
    }

    public static TagRegistries regs() {
        TagRegistries r = regs;
        if (r == null) throw new IllegalStateException("the item registry is not installed");
        return r;
    }

    public static boolean installed() { return regs != null; }

    /** 지금 깔린 레지스트리(없으면 null) — 풀어 둔 아이템 값이 이 레지스트리의 것인지 견줄 때. */
    public static TagRegistries regsOrNull() { return regs; }

    private static volatile org.domi.furnace.server.net.registry.TagSet tags;

    /** 데이터 팩 리로드마다 지금 태그(아이템·블록 등)를 건다. */
    public static void installTags(org.domi.furnace.server.net.registry.TagSet t) { tags = t; }

    /** 지금 걸린 태그(아직 안 걸렸으면 null). */
    public static org.domi.furnace.server.net.registry.TagSet tagSet() { return tags; }

    private static final class VanillaTags {
        static final org.domi.furnace.server.net.registry.TagSet SET = org.domi.furnace.server.net.registry.TagSet.load("registries/tags-" + GameVersion.RESOURCE_TAG + ".txt");
    }

    /**
     * 게임 규칙(블록·엔티티·아이템·피해·게임 이벤트 태그 질문)이 읽는 태그 표. 데이터 팩 관리자가 건 표(데이터 팩·플러그인이 바꾼 것 포함)이고,
     * 아직 안 걸렸으면(데이터 팩 없이 도는 시험 서버) jar 에 든 바닐라 1.21.1 태그다. 바닐라는 `/reload` 때마다 이 표가 새로 바뀐다.
     * 호출처는 이 표를 오래 들고 있지 말고 표 객체가 바뀌었는지(`!=`)로 자기 캐시를 새로 만든다.
     */
    public static org.domi.furnace.server.net.registry.TagSet gameplayTags() {
        var t = tags;
        return t != null ? t : VanillaTags.SET;
    }

    /** 그 레지스트리 태그에 id 가 들어 있는가(태그가 없거나 아직 안 걸렸으면 거짓). */
    public static boolean isInTag(String registry, String tag, int id) {
        var t = tags;
        if (t == null) return false;
        int[] ids = t.ids(registry, tag.indexOf(':') < 0 ? "minecraft:" + tag : tag);
        if (ids == null) return false;
        for (int v : ids) if (v == id) return true;
        return false;
    }

    /** 그 레지스트리에 그 태그가 있는가(태그가 아직 안 걸렸으면 거짓). */
    public static boolean hasTag(String registry, String tag) {
        var t = tags;
        return t != null && t.ids(registry, tag.indexOf(':') < 0 ? "minecraft:" + tag : tag) != null;
    }

    /** 그 레지스트리의 태그 이름들(태그가 아직 안 걸렸으면 빈 목록). */
    public static List<ResourceId> tagNames(String registry) {
        var t = tags;
        if (t == null) return List.of();
        List<ResourceId> out = new java.util.ArrayList<>();
        var m = t.tagsOf(registry);
        if (m != null) for (String k : m.keySet()) out.add(ResourceId.parse(k));
        return out;
    }

    /** 태그의 엔트리 숫자 id들(태그 파일에 적힌 순서, 없으면 빈 배열). */
    public static int[] tagEntries(String registry, String tag) {
        var t = tags;
        if (t == null) return new int[0];
        int[] ids = t.ids(registry, tag.indexOf(':') < 0 ? "minecraft:" + tag : tag);
        return ids == null ? new int[0] : ids.clone();
    }

    /** 이름 → 숫자 id(없으면 null). */
    public static Integer id(String registry, String name) {
        ResourceId rid = ResourceId.tryParse(name);
        return rid == null ? null : regs().id(registry, rid);
    }

    /** 숫자 id → 이름(범위 밖이면 null). */
    public static String name(String registry, int id) {
        List<ResourceId> l = names.computeIfAbsent(registry, k -> regs().names(k));
        int i = id - regs().firstId(registry);
        return i >= 0 && i < l.size() ? l.get(i).toString() : null;
    }

    public static int size(String registry) { return names.computeIfAbsent(registry, k -> regs().names(k)).size(); }
}
