// 구조물 템플릿 저장소 다리(api.internal.TemplateStore) — 서버 TemplateManager 하나를 이름·손잡이로 보인다.
package org.domi.furnace.server.plugin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.domi.furnace.api.internal.TemplateStore;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;

final class TemplateStoreImpl implements TemplateStore {

    private final TemplateManager mgr;

    TemplateStoreImpl(TemplateManager mgr) { this.mgr = mgr; }

    private Entry entry(Optional<StructureTemplate> t) { return t == null ? null : new Entry(t.map(v -> new TemplateRef(v, mgr)).orElse(null)); }

    private static Optional<StructureTemplate> unwrap(Template t) { return t == null ? Optional.empty() : Optional.of(TemplateRef.unwrap(t)); }

    @Override public Entry entry(String id) { return entry(mgr.rawEntry(StructuresImpl.key(id))); }

    @Override
    public Set<String> names() {
        Set<String> out = new LinkedHashSet<>();
        for (ResourceId id : mgr.names()) out.add(id.toString());
        return out;
    }

    @Override public Entry put(String id, Template template) { return entry(mgr.putEntry(StructuresImpl.key(id), unwrap(template))); }

    @Override public Entry putIfAbsent(String id, Template template) { return entry(mgr.putEntryIfAbsent(StructuresImpl.key(id), unwrap(template))); }

    @Override public Entry remove(String id) { return entry(mgr.removeEntry(StructuresImpl.key(id))); }

    @Override public Optional<Template> read(String id) { return mgr.loadUncached(StructuresImpl.key(id)).map(v -> new TemplateRef(v, mgr)); }

    @Override
    public List<String> list() {
        List<String> out = new ArrayList<>();
        for (ResourceId id : mgr.listTemplates()) out.add(id.toString());
        return out;
    }

    @Override public Path generatedFolder() { return mgr.generatedDir(); }

    @Override public String author(Template template) { return TemplateRef.unwrap(template).author(); }

    @Override public void author(Template template, String author) { TemplateRef.unwrap(template).author(author); }

    @Override public long version(Template template) { return TemplateRef.unwrap(template).version(); }

    @Override
    public void rewrite(Template template, NbtCompound nbt) {
        // 저장할 때와 같은 모양(지금 판)이라 데이터 픽서를 거치지 않는다
        TemplateRef.unwrap(template).rewrite(StructureTemplate.fromNbt(mgr.registry(), ApiNbt.toServer(nbt)));
    }

    @Override public void outside(Consumer<String> settle) { mgr.outside(settle == null ? null : id -> settle.accept(id == null ? null : id.toString())); }
}
