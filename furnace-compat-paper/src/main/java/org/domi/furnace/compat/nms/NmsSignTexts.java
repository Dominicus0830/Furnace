package org.domi.furnace.compat.nms;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtList;
import org.domi.furnace.api.nbt.NbtType;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 표지판 줄, 2026-12-20): Paper {@code SignBlockEntity} 의 {@code frontText}·{@code backText}(SignText)·{@code isWaxed}.
 * 월드의 보기는 서버 표지판의 같은 이름 필드를 그 칸의 주인 스레드에서 읽고 쓴다({@link NmsBlockEntityFields} — 면은 저장 꼴 NBT 로 오간다).
 * 떨어진 것은 저장 꼴의 {@code front_text}·{@code back_text}·{@code is_waxed} 를 읽고 쓴다. 쓰기는 Paper 필드 대입처럼 값만 바꾼다.
 * <p>바닐라 SignText 는 불변 값이고 표지판은 같은 객체를 들고 있다({@code setText} 가 {@code !=} 로 바뀜을 본다). 그래서 보기마다 마지막에 주고받은
 * (저장 꼴, 객체) 짝을 기억해 서버 값이 그대로면 같은 객체를 돌려준다.
 */
public final class NmsSignTexts {

    private NmsSignTexts() {}

    private static final String[] KEYS = {"SignBlockEntity#frontText", "SignBlockEntity#backText"};
    private static final String[] TAGS = {"front_text", "back_text"};

    /** 보기 → [앞 저장 꼴, 앞 객체, 뒤 저장 꼴, 뒤 객체]. */
    private static final Map<BlockEntity, Object[]> LAST = new WeakHashMap<>();

    private static boolean inWorld(BlockEntity be) { return be.furnaceViewChunk() != null; }

    public static SignText frontText(BlockEntity be) { return text(be, 0); }

    public static void frontText(BlockEntity be, SignText t) { setText(be, 0, t); }

    public static SignText backText(BlockEntity be) { return text(be, 1); }

    public static void backText(BlockEntity be, SignText t) { setText(be, 1, t); }

    public static boolean waxed(BlockEntity be) {
        return inWorld(be) ? (Boolean) NmsBlockEntityFields.named(be, "SignBlockEntity#isWaxed") : be.furnaceDetachedSave().getBoolean("is_waxed");
    }

    public static void waxed(BlockEntity be, boolean v) {
        if (inWorld(be)) {
            NmsBlockEntityFields.setNamed(be, "SignBlockEntity#isWaxed", v);
            return;
        }
        NbtCompound n = be.furnaceDetachedSave();
        n.putBoolean("is_waxed", v);
        be.furnaceDetachedLoad(n);
    }

    private static SignText text(BlockEntity be, int side) {
        NbtCompound tag = inWorld(be) ? (NbtCompound) NmsBlockEntityFields.named(be, KEYS[side]) : detachedTag(be, side);
        synchronized (LAST) {
            Object[] last = LAST.get(be);
            if (last != null && tag.equals(last[side * 2])) return (SignText) last[side * 2 + 1];
        }
        SignText t = fromTag(tag);
        remember(be, side, tag, t);
        return t;
    }

    private static void setText(BlockEntity be, int side, SignText t) {
        if (t == null) throw new NullPointerException("sign text");   // 바닐라 필드에 null 을 넣으면 저장·갱신 때 터진다 — 서버에는 넣지 않는다
        NbtCompound tag = toTag(t);
        if (inWorld(be)) NmsBlockEntityFields.setNamed(be, KEYS[side], tag);
        else {
            NbtCompound n = be.furnaceDetachedSave();
            n.putCompound(TAGS[side], tag);
            be.furnaceDetachedLoad(n);
        }
        remember(be, side, inWorld(be) ? (NbtCompound) NmsBlockEntityFields.named(be, KEYS[side]) : detachedTag(be, side), t);
    }

    private static void remember(BlockEntity be, int side, NbtCompound tag, SignText t) {
        synchronized (LAST) {
            Object[] last = LAST.computeIfAbsent(be, k -> new Object[4]);
            last[side * 2] = tag;
            last[side * 2 + 1] = t;
        }
    }

    /** 떨어진 표지판의 면(저장 꼴에 없으면 바닐라 새 표지판의 빈 면). */
    private static NbtCompound detachedTag(BlockEntity be, int side) {
        NbtCompound all = be.furnaceDetachedSave();
        return all.contains(TAGS[side], NbtType.COMPOUND) ? all.getCompound(TAGS[side]) : toTag(new SignText());
    }

    /** 바닐라 SignText 코덱 읽기: messages 4줄(JSON), filtered_messages(없으면 messages), color(없거나 모르면 검정), has_glowing_text. */
    public static SignText sign(NbtCompound tag) { return fromTag(tag); }

    /** 호환 모듈 전용: 면의 저장 꼴. */
    public static NbtCompound tag(SignText t) { return toTag(t); }

    static SignText fromTag(NbtCompound tag) {
        Component[] m = lines(tag, "messages");
        if (m == null) throw new IllegalStateException("sign text without four messages: " + tag);
        Component[] f = lines(tag, "filtered_messages");
        DyeColor color = DyeColor.byName(tag.getString("color"), DyeColor.BLACK);
        return new SignText(m, f == null ? m.clone() : f, color, tag.getBoolean("has_glowing_text"));
    }

    private static Component[] lines(NbtCompound tag, String key) {
        if (!tag.contains(key, NbtType.LIST)) return null;
        NbtList l = tag.getList(key);
        if (l.size() != 4) return null;
        Component[] out = new Component[4];
        for (int i = 0; i < 4; i++) out[i] = Component.Serializer.fromJson(l.getString(i), null);
        return out;
    }

    /** 바닐라 SignText 코덱 쓰기: filtered_messages 는 messages 와 다를 때만. */
    static NbtCompound toTag(SignText t) {
        NbtCompound out = new NbtCompound();
        Component[] m = t.getMessages(false), f = t.getMessages(true);
        out.putList("messages", list(m));
        if (!java.util.Arrays.equals(m, f)) out.putList("filtered_messages", list(f));
        out.putString("color", t.getColor().getName());
        out.putBoolean("has_glowing_text", t.hasGlowingText());
        return out;
    }

    private static NbtList list(Component[] lines) {
        NbtList l = new NbtList();
        for (Component c : lines) l.add(Component.Serializer.toJson(c, null));
        return l;
    }
}
