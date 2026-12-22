package org.domi.furnace.compat.nms;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 블록 엔티티 안쪽 상태를 잇는 필드 보기들이 함께 쓰는 길(2026-12-22). 월드의 보기는 서버 블록 엔티티의 값을 그 칸의 주인 스레드에서 읽고 쓰고
 * ({@link NmsBlockEntityFields}), 월드 밖 블록 엔티티는 자기 저장 꼴에서 읽고 쓴다. 저장되지 않는 값은 월드 밖이면 그 객체에 딸린 값으로 둔다.
 */
final class NmsBlockEntityState {

    private NmsBlockEntityState() {}

    static boolean inWorld(BlockEntity be) { return be.furnaceViewChunk() != null; }

    /** 월드: 서버 값 key, 월드 밖: 저장 꼴에서 saved 로. */
    static Object read(BlockEntity be, String key, Function<NbtCompound, Object> saved) {
        return inWorld(be) ? NmsBlockEntityFields.named(be, key) : saved.apply(be.furnaceDetachedSave());
    }

    /** 월드: 서버 값 key 를 v 로, 월드 밖: 저장 꼴을 saved 로 고친다. */
    static void write(BlockEntity be, String key, Object v, Consumer<NbtCompound> saved) {
        if (inWorld(be)) {
            NmsBlockEntityFields.setNamed(be, key, v);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        saved.accept(n);
        be.furnaceDetachedLoad(n);
    }

    /** 문자열 한 칸(저장 꼴 이름 tag, 없으면 null). */
    static String text(BlockEntity be, String key, String tag) {
        return (String) read(be, key, n -> n.contains(tag) ? n.getString(tag) : null);
    }

    static void text(BlockEntity be, String key, String tag, String v) {
        write(be, key, v, n -> {
            if (v == null) n.remove(tag);
            else n.putString(tag, v);
        });
    }

    static ResourceLocation name(BlockEntity be, String key, String tag) {
        String s = text(be, key, tag);
        return s == null || s.isEmpty() ? null : ResourceLocation.parse(s);
    }

    static void name(BlockEntity be, String key, String tag, ResourceLocation v) { text(be, key, tag, v == null ? null : v.toString()); }

    /** 저장되지 않는 값: 월드 밖이면 그 객체에 딸린 값(처음은 first — Paper 필드의 처음 값). */
    static Object unsaved(BlockEntity be, String key, Object first) {
        return inWorld(be) ? NmsBlockEntityFields.named(be, key) : be.furnaceOwn(key, () -> first);
    }

    static void setUnsaved(BlockEntity be, String key, Object v) {
        if (inWorld(be)) NmsBlockEntityFields.setNamed(be, key, v);
        else be.furnaceSetOwn(key, v);
    }

    private record Memo(Object saved, Object value) {}

    /** 서버 값이 그대로면 지난번과 같은 객체를 준다(바닐라 필드는 늘 같은 객체다). */
    @SuppressWarnings("unchecked")
    static <S, T> T same(BlockEntity be, String key, S saved, Function<S, T> make) {
        if (be.furnaceOwn("memo:" + key, () -> null) instanceof Memo m && Objects.equals(m.saved, saved)) return (T) m.value;
        T v = saved == null ? null : make.apply(saved);
        remember(be, key, saved, v);
        return v;
    }

    /** 방금 넣은 객체를 기억한다(saved 는 넣은 뒤 다시 읽은 서버 값). */
    static void remember(BlockEntity be, String key, Object saved, Object value) { be.furnaceSetOwn("memo:" + key, new Memo(saved, value)); }

    static String itemId(net.minecraft.world.item.Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }

}
