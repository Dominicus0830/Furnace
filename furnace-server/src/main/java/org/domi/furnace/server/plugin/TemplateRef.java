// 구조물 템플릿 손잡이(API Template) — 서버 StructureTemplate 객체를 그대로 감싼다. 고치기(fill)는 그 객체를 제자리에서 바꾸므로
// 저장소에 넣은 같은 객체를 보는 모든 손잡이·구조물 블록·/place template 에 보인다(Paper CraftStructure 가 템플릿을 감싸는 것과 같다).
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.persistence.PersistentDataContainer;
import org.domi.furnace.api.structure.Template;
import org.domi.furnace.api.structure.TemplateBlock;
import org.domi.furnace.api.structure.TemplateEntity;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;
import org.domi.furnace.server.world.gen.structure.template.TemplateManager;

final class TemplateRef implements Template {

    final StructureTemplate t;
    private final TemplateManager mgr;

    TemplateRef(StructureTemplate t, TemplateManager mgr) {
        this.t = t;
        this.mgr = mgr;
    }

    static StructureTemplate unwrap(Template template) {
        java.util.Objects.requireNonNull(template, "template");
        if (template instanceof TemplateRef r) return r.t;
        throw new IllegalArgumentException("not a template of this server: " + template);
    }

    @Override public int sizeX() { return t.sizeX; }

    @Override public int sizeY() { return t.sizeY; }

    @Override public int sizeZ() { return t.sizeZ; }

    @Override public int paletteCount() { return t.palettes().size(); }

    @Override
    public List<TemplateBlock> blocks(int palette) {
        List<StructureTemplate.BlockInfo> infos = t.palettes().get(palette);
        List<TemplateBlock> out = new ArrayList<>(infos.size());
        for (StructureTemplate.BlockInfo b : infos) {
            out.add(new TemplateBlock(b.x(), b.y(), b.z(), ApiConvert.block(b.state(), mgr.registry()), b.nbt() == null ? null : ApiNbt.toApi(b.nbt())));
        }
        return out;
    }

    @Override public int blockCount(int palette) { return t.palettes().get(palette).size(); }

    @Override
    public List<TemplateEntity> entities() {
        List<TemplateEntity> out = new ArrayList<>();
        for (StructureTemplate.EntityInfo e : t.entities()) {
            out.add(new TemplateEntity(e.x(), e.y(), e.z(), e.bx(), e.by(), e.bz(), ApiNbt.toApi(e.nbt())));
        }
        return out;
    }

    @Override public int entityCount() { return t.entities().size(); }

    @Override public NbtCompound toNbt() { return ApiNbt.toApi(t.toNbt(mgr.table())); }

    @Override
    public <T> T persistentData(Function<PersistentDataContainer, T> op) {
        var tag = t.bukkitValues();
        synchronized (tag) {
            return op.apply(new NbtPersistentData(tag, false));
        }
    }

    @Override public boolean sameTemplate(Template other) { return other instanceof TemplateRef r && r.t == t; }
}
