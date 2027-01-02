// 플러그인이 코드로 등록·고친 전리품 표(API LootTables#register·modify). 데이터 팩 JSON 위에 등록 순서로 겹치고, /reload 때 다시 건다.
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.domi.furnace.server.data.StrictJson;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LootEdits {

    private static final Logger log = LoggerFactory.getLogger(LootEdits.class);

    /** needsBase: 고치기(앞 표가 없으면 건너뜀). 아니면 등록(앞 표를 덮는다). */
    private record Edit(Object owner, String key, boolean needsBase, UnaryOperator<String> op) {}

    /** 등록 순서. 접근은 this 잠금 안. */
    private final List<Edit> edits = new ArrayList<>();

    /**
     * owner 의 편집을 더하고 data 의 그 표를 다시 만든다. 결과가 표로 읽히지 않거나(고치기인데) 고칠 표가 없으면 IllegalArgumentException 이고
     * 아무것도 바뀌지 않는다.
     */
    public synchronized void add(Object owner, String key, boolean needsBase, UnaryOperator<String> op, ResourceManager rm, LootData data) {
        String id = ResourceId.parse(key).toString();
        Edit edit = new Edit(owner, id, needsBase, op);
        JsonElement before = fold(id, base(rm, id));
        if (needsBase && before == null) throw new IllegalArgumentException("no such loot table: " + id);
        LootTable table;
        try {
            table = data.parseTable(run(edit, before));
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("not a loot table (" + id + "): " + ex.getMessage(), ex);
        }
        edits.add(edit);
        data.putTable(id, table);
    }

    /** owner(그리고 key 가 있으면 그 표)의 편집을 되돌린다. 되돌린 것이 있으면 true. */
    public synchronized boolean remove(Object owner, String key, ResourceManager rm, LootData data) {
        String id = key == null ? null : ResourceId.parse(key).toString();
        Set<String> touched = new LinkedHashSet<>();
        edits.removeIf(e -> {
            if (e.owner != owner || id != null && !e.key.equals(id)) return false;
            touched.add(e.key);
            return true;
        });
        for (String k : touched) rebuild(k, rm, data);
        return !touched.isEmpty();
    }

    /** 편집이 걸린 표를 모두 다시 만든다(데이터 팩을 바꿔 건 뒤 — 읽는 동안 더해진 편집도 반영). */
    public synchronized void refresh(ResourceManager rm, LootData data) {
        Set<String> keys = new LinkedHashSet<>();
        for (Edit e : edits) keys.add(e.key);
        for (String k : keys) rebuild(k, rm, data);
    }

    /** 데이터 팩에서 읽은 표 JSON 위에 겹친다(읽기 중). */
    synchronized void applyTo(Map<String, JsonElement> tables) {
        Set<String> keys = new LinkedHashSet<>();
        for (Edit e : edits) keys.add(e.key);
        for (String k : keys) {
            JsonElement out = fold(k, tables.get(k));
            if (out != null) tables.put(k, out);
        }
    }

    private void rebuild(String key, ResourceManager rm, LootData data) {
        JsonElement json = fold(key, base(rm, key));
        LootTable table = null;
        if (json != null) {
            try {
                table = data.parseTable(json);
            } catch (RuntimeException ex) {
                log.error(Lang.t("loot.plugin-table-failed", key), ex);
                return;
            }
        }
        data.putTable(key, table);
    }

    /** key 에 걸린 편집을 차례로. 던지거나 JSON 이 아닌 편집은 기록하고 건너뛴다. */
    private JsonElement fold(String key, JsonElement base) {
        JsonElement cur = base;
        for (Edit e : edits) {
            if (!e.key.equals(key) || e.needsBase && cur == null) continue;
            try {
                cur = run(e, cur);
            } catch (RuntimeException ex) {
                log.error(Lang.t("loot.plugin-table-failed", key), ex);
            }
        }
        return cur;
    }

    private static JsonElement run(Edit e, JsonElement before) {
        String out = e.op.apply(before == null ? null : before.toString());
        if (out == null) throw new IllegalStateException("the editor returned null");
        return JsonParser.parseString(out);
    }

    /** 데이터 팩의 그 표 JSON, 없거나 읽지 못하면 null. */
    private static JsonElement base(ResourceManager rm, String key) {
        ResourceId id = ResourceId.parse(key);
        var res = rm.getResource(id.withPath("loot_table/" + id.path() + ".json"));
        if (res.isEmpty()) return null;
        try (InputStream in = res.get().open().get()) {
            return StrictJson.parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (Exception ex) {
            log.error(Lang.t("loot.plugin-table-failed", key), ex);
            return null;
        }
    }
}
