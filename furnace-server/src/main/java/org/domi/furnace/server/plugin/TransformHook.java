// API 변형기(TemplateTransform)를 배치 갈고리로 — 플러그인 Structure#place 와 구조물 생성 이벤트가 같이 쓴다. 여럿이면 더한 차례대로 앞의 결과를 받는다.
package org.domi.furnace.server.plugin;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.structure.TemplateBlock;
import org.domi.furnace.api.structure.TemplateTransform;
import org.domi.furnace.api.worldgen.DecorationRegion;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.gen.GenHooks;
import org.domi.furnace.server.world.gen.structure.template.PlaceHook;
import org.domi.furnace.server.world.gen.structure.template.StructureTemplate;

/**
 * @param region  변형기가 읽고 쓰는 영역. finish 가 닫는다.
 * @param guarded 월드 생성 중인가 — 변형기가 던지면 기록하고 그 변형기만 건너뛴다(청크 하나가 영영 만들어지지 않는 것을 막는다).
 *                명령·플러그인 배치면 부른 쪽으로 그대로 던진다.
 */
record TransformHook(List<TemplateTransform> transforms, DecorationRegion region, BlockRegistry registry, boolean guarded) implements PlaceHook {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(TransformHook.class);
    private static final java.util.concurrent.atomic.AtomicLong FAILURES = new java.util.concurrent.atomic.AtomicLong();

    /** 변형기 하나를 돌린다. 던졌으면(guarded) otherwise. */
    private <T> T run(TemplateTransform t, java.util.function.Supplier<T> call, T otherwise) {
        if (!guarded) return call.get();
        try {
            return call.get();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            long n = FAILURES.incrementAndGet();
            if (n <= 10 || n % 1000 == 0) {
                LOG.warn(org.domi.furnace.server.i18n.Lang.t("structure.transform-failed", t.getClass().getName(), region.originChunkX(), region.originChunkZ(), n), e);
            }
            return otherwise;
        }
    }

    @Override
    public boolean transformsBlocks() {
        for (TemplateTransform t : transforms) if (t.transformsBlocks()) return true;
        return false;
    }

    @Override
    public StructureTemplate.BlockInfo block(StructureTemplate.BlockInfo c) {
        TemplateBlock b = new TemplateBlock(c.x(), c.y(), c.z(), ApiConvert.block(c.state(), registry), c.nbt() == null ? null : ApiNbt.toApi(c.nbt()));
        for (TemplateTransform t : transforms) {
            if (!t.transformsBlocks()) continue;
            TemplateBlock in = b;
            b = run(t, () -> Objects.requireNonNull(t.block(region, in), "BlockState can't be null"), in);
        }
        return new StructureTemplate.BlockInfo(c.x(), c.y(), c.z(), ApiConvert.stateId(b.data(), registry), b.nbt() == null ? null : ApiNbt.toServer(b.nbt()));
    }

    /** 바뀌지 않았으면 받은 것 그대로(부른 쪽이 다시 만들지 않게). */
    @Override
    public NbtCompound entity(NbtCompound entity) {
        org.domi.furnace.api.nbt.NbtCompound in = ApiNbt.toApi(entity), out = in;
        for (TemplateTransform t : transforms) {
            org.domi.furnace.api.nbt.NbtCompound now = out;
            out = run(t, () -> t.entity(region, now), now);
            if (out == null) return null;
        }
        return out == in || out.equals(ApiNbt.toApi(entity)) ? entity : ApiNbt.toServer(out);
    }

    @Override
    public void finish() {
        try {
            for (TemplateTransform t : transforms) {
                run(t, () -> {
                    t.finish(region);
                    return null;
                }, null);
            }
        } finally {
            GenHooks.close(region);
        }
    }
}
