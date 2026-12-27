// 아이템 스택에 붙은 NBT(바닐라 1.20.1 ItemStack.tag). 바뀌지 않는다 — 고치려면 copy() 를 고쳐 새로 만든다(ItemStack.edit).
// 자주 읽는 값(내구도·부서지지 않음·인챈트)과 보낼 바이트·해시는 처음 물을 때 한 번만 풀어 둔다. 모두 태그 내용만으로 정해지는 값이라
// 두 스레드가 동시에 풀어도 같은 결과다.
package org.domi.furnace.server.item;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtTags;

@VanillaPort("net.minecraft.world.item.ItemStack")
public final class ItemTag {

    /** 태그가 없음(바닐라 tag == null). 빈 태그 {} 와는 다르다 — 겹치기 판정에서 서로 다른 아이템이다. */
    public static final ItemTag NONE = new ItemTag(null);

    /** {Damage:0} — 내구도 있는 아이템을 새로 만들면 붙는 태그. */
    public static final ItemTag UNDAMAGED = ofDamage(0);

    private final NbtCompound nbt;

    private ItemTag(NbtCompound nbt) { this.nbt = nbt; }

    private static ItemTag ofDamage(int damage) {
        NbtCompound c = new NbtCompound();
        c.putInt("Damage", damage);
        return of(c);
    }

    /** nbt 를 그대로 가져와 굳힌다(부른 쪽은 더 고칠 수 없다). null 이면 태그 없음. */
    public static ItemTag of(NbtCompound nbt) { return nbt == null ? NONE : new ItemTag(nbt.freeze()); }

    /** 복사해 굳힌다. 이미 굳은 태그면 복사하지 않는다. */
    public static ItemTag copyOf(NbtCompound nbt) { return nbt == null ? NONE : of(nbt.isFrozen() ? nbt : nbt.copy()); }

    public boolean present() { return nbt != null; }

    /** ItemStack.hasTag: 빈 태그 {} 는 있어도 없는 것으로 친다. */
    public boolean hasTag() { return nbt != null && !nbt.isEmpty(); }

    /** 굳은 태그(없으면 null). 읽기만 한다. 다른 저장 나무에 넣을 때는 {@link #copy()} 를 쓴다. */
    public NbtCompound nbt() { return nbt; }

    /** 고칠 수 있는 복사본(없으면 null). */
    public NbtCompound copy() { return nbt == null ? null : nbt.copy(); }

    private ItemTag withoutDamage;

    /** Damage 를 뺀 태그(남은 것이 없으면 태그 없음). 플러그인 API 로 넘길 때 쓴다. */
    public ItemTag withoutDamage() {
        ItemTag t = withoutDamage;
        if (t == null) {
            NbtCompound c = copyOrNew();
            c.remove("Damage");
            withoutDamage = t = c.isEmpty() ? NONE : of(c);
        }
        return t;
    }

    /** 바닐라 getOrCreateTag 의 복사본. */
    public NbtCompound copyOrNew() { return nbt == null ? new NbtCompound() : nbt.copy(); }

    // ------------------------------------------------------------------ 읽기(없거나 종류가 다르면 바닐라 기본값)

    public Object get(String key) { return nbt == null ? null : nbt.tags().get(key); }

    public boolean contains(String key) { return nbt != null && nbt.contains(key); }

    /** 바닐라 contains(key, type) — type 99 는 모든 숫자. */
    public boolean contains(String key, int type) { return nbt != null && nbt.contains(key, type); }

    public String getString(String key) { return nbt == null ? "" : nbt.getString(key); }

    public int getInt(String key) { return nbt == null ? 0 : nbt.getInt(key); }

    public boolean getBoolean(String key) { return nbt != null && nbt.getBoolean(key); }

    /** 바닐라 ItemStack.getTagElement: compound 가 아니면 null. */
    public NbtCompound element(String key) { return get(key) instanceof NbtCompound c ? c : null; }

    /** 바닐라 getList(key, type). */
    public NbtList getList(String key, byte type) { return nbt == null ? new NbtList(NbtIo.TAG_END) : nbt.getList(key, type); }

    /** 태그의 키 수(태그가 없으면 0). */
    public int size() { return nbt == null ? 0 : nbt.tags().size(); }

    // ------------------------------------------------------------------ 풀어 둔 값

    private record Read(int damage, boolean unbreakable, Enchants enchantments) {}

    private Read read;

    private Read read() {
        Read r = read;
        if (r == null) read = r = new Read(getInt("Damage"), getBoolean("Unbreakable"), Enchants.of(nbt, "Enchantments"));
        return r;
    }

    /** 바닐라 getDamageValue: 자르지 않은 값. */
    public int damage() { return nbt == null ? 0 : read().damage; }

    public boolean unbreakable() { return nbt != null && read().unbreakable; }

    /** "Enchantments" 목록. */
    public Enchants enchantments() { return nbt == null ? Enchants.EMPTY : read().enchantments; }

    /** "StoredEnchantments" 목록(인챈트 책). */
    public Enchants storedEnchantments() { return nbt == null ? Enchants.EMPTY : Enchants.of(nbt, "StoredEnchantments"); }

    /** 인챈트 목록 {id, lvl}[] 을 푼 것. ids 는 네임스페이스를 붙인 이름(읽을 수 없으면 null), levels 는 0..255 로 자른 레벨. */
    public record Enchants(String[] ids, int[] levels) {
        static final Enchants EMPTY = new Enchants(new String[0], new int[0]);

        static Enchants of(NbtCompound tag, String key) {
            NbtList l = tag.getList(key, NbtIo.TAG_COMPOUND);
            if (l.size() == 0) return EMPTY;
            String[] ids = new String[l.size()];
            int[] levels = new int[ids.length];
            for (int i = 0; i < ids.length; i++) {
                NbtCompound e = l.getCompound(i);
                var id = org.domi.furnace.server.data.ResourceId.tryParse(e.getString("id"));
                ids[i] = id == null ? null : id.toString();
                levels[i] = Math.clamp(e.getInt("lvl"), 0, 255);
            }
            return new Enchants(ids, levels);
        }

        public int size() { return ids.length; }

        /** EnchantmentHelper.getItemEnchantmentLevel: 그 이름의 첫 항목. */
        public int level(String enchantment) {
            for (int i = 0; i < ids.length; i++) if (enchantment.equals(ids[i])) return levels[i];
            return 0;
        }

        /** 그 이름의 항목을 모두 더한 레벨. */
        public int levelSum(String enchantment) {
            int sum = 0;
            for (int i = 0; i < ids.length; i++) if (enchantment.equals(ids[i])) sum += levels[i];
            return sum;
        }
    }

    // ------------------------------------------------------------------ 패킷 바이트

    /** volatile: 다른 스레드가 배열 내용까지 다 쓰인 것을 보게 한다. */
    private volatile byte[] network;

    /** FriendlyByteBuf.writeNbt(tag): 태그가 없으면 0 하나. */
    public void write(ByteBuf buf) {
        if (nbt == null) {
            buf.writeByte(NbtIo.TAG_END);
            return;
        }
        byte[] b = network;
        if (b == null) {
            ByteBuf tmp = Unpooled.buffer();
            NbtVals.writeNetwork(tmp, nbt);
            b = new byte[tmp.readableBytes()];
            tmp.readBytes(b);
            network = b;
        }
        buf.writeBytes(b);
    }

    /** FriendlyByteBuf.readNbt. */
    public static ItemTag read(ByteBuf buf) { return read(NbtVals.readNetwork(buf)); }

    /** 클라이언트가 보낸 아이템의 태그({@link NbtVals#CLIENT_ITEM_DEPTH}). */
    public static ItemTag readFromClient(ByteBuf buf) { return read(NbtVals.readNetwork(buf, NbtVals.CLIENT_ITEM_DEPTH)); }

    private static ItemTag read(Object v) {
        if (v == null) return NONE;
        if (!(v instanceof NbtCompound c)) throw new CodecException("Root tag must be a named compound tag");
        return of(c);
    }

    // ------------------------------------------------------------------ Paper

    /** Paper ItemStack.processEnchantOrder: "Enchantments" 가 둘 이상이면 id 글자 순으로 둔다(같은 id 끼리는 차례 그대로). nbt 를 고친다. */
    public static void sortEnchantments(NbtCompound nbt) {
        NbtList l = nbt.getList("Enchantments", NbtIo.TAG_COMPOUND);
        if (l.size() < 2) return;
        List<Object> sorted = new ArrayList<>(l.items());
        sorted.sort(java.util.Comparator.comparing(o -> ((NbtCompound) o).getString("id")));
        if (sorted.equals(l.items())) return;
        NbtList out = new NbtList(NbtIo.TAG_COMPOUND);
        for (Object o : sorted) out.add(o);
        nbt.putList("Enchantments", out);
    }

    // ------------------------------------------------------------------ 같음

    private int hash;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ItemTag t)) return false;
        if (nbt == null || t.nbt == null) return nbt == t.nbt;
        return nbt == t.nbt || (hash == 0 || t.hash == 0 || hash == t.hash) && NbtTags.equal(nbt, t.nbt);
    }

    @Override
    public int hashCode() {
        if (nbt == null) return 0;
        int h = hash;
        if (h == 0) {
            h = NbtTags.hash(nbt);
            hash = h = h == 0 ? 1 : h;
        }
        return h;
    }

    /** SNBT(키 정렬, 바닐라 CompoundTag.toString). 태그가 없으면 빈 글자. */
    @Override
    public String toString() { return nbt == null ? "" : Snbt.write(nbt); }
}
