// 아이템에 붙은 NBT(바닐라 1.20.1 ItemStack.tag). 불변이라 스택끼리 나눠 갖고 어느 스레드에서 읽어도 된다.
// 태그 없음(NONE)과 빈 태그({})는 서로 다르다. 닳지 않은 내구도(Damage 0)는 적지 않는다 — 서버가 안쪽 아이템으로 바꿀 때 붙인다.
package org.domi.furnace.api.item;

import java.util.Objects;
import org.domi.furnace.api.nbt.NbtCompound;

public final class ItemTag {

    /** 태그 없음. */
    public static final ItemTag NONE = new ItemTag("", null);

    /** 서버가 풀어 둔 값. 플러그인이 만든 태그는 서버가 처음 읽을 때 붙인다(불변 객체만 — 경합 공개해도 안전하다). */
    private Object compiled;
    /** 키를 정렬한 SNBT(태그가 없으면 빈 글자). 서버가 넘긴 태그는 처음 물을 때 만든다. */
    private String snbt;

    private ItemTag(String snbt, Object compiled) {
        this.snbt = snbt;
        this.compiled = compiled;
    }

    /** SNBT 묶음({@code {display:{Name:'"검"'}}}). 묶음이 아니거나 문법이 틀리면 {@link org.domi.furnace.api.nbt.SnbtParseException}. */
    public static ItemTag parse(String snbt) { return of(NbtCompound.parse(Objects.requireNonNull(snbt, "snbt"))); }

    /** 묶음의 사본을 담은 태그. null 이면 {@link #NONE}. */
    public static ItemTag of(NbtCompound nbt) { return nbt == null ? NONE : new ItemTag(nbt.toString(), null); }

    /** 서버 구현 전용: 서버가 가진 값으로 만든다. SNBT 는 {@link ItemSupport#tagSnbt} 가 만든다. */
    public static ItemTag ofServer(Object compiled) { return new ItemTag(null, Objects.requireNonNull(compiled, "compiled")); }

    public boolean present() { return this != NONE; }

    /** 키를 정렬한 한 줄 SNBT(태그가 없으면 빈 글자). */
    public String snbt() {
        String s = snbt;
        if (s == null) snbt = s = ItemSupport.get().tagSnbt(compiled);
        return s;
    }

    /** 고쳐도 이 태그에 닿지 않는 사본(태그가 없으면 빈 묶음). */
    public NbtCompound nbt() { return present() ? NbtCompound.parse(snbt()) : new NbtCompound(); }

    /** 서버 구현 전용. */
    public Object compiled() { return compiled; }

    /** 서버 구현 전용. */
    public void compiled(Object value) { compiled = value; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof ItemTag t && present() && t.present() && (compiled != null && compiled == t.compiled || snbt().equals(t.snbt()));
    }

    @Override
    public int hashCode() { return present() ? snbt().hashCode() : 0; }

    @Override
    public String toString() { return snbt(); }
}
