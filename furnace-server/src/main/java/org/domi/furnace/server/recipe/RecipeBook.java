// 플레이어 레시피 북(바닐라 ServerRecipeBook) — 아는 레시피·새로 강조할 레시피·책 설정 4종(열림·제작 가능 필터).
// 집합은 바닐라처럼 HashSet(ResourceId.hashCode = 바닐라 해시)이라 패킷·저장 순서도 바닐라와 같다.
package org.domi.furnace.server.recipe;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.RecipeBookAdd;
import org.domi.furnace.server.net.protocol.play.RecipeBookRemove;
import org.domi.furnace.server.net.protocol.play.RecipeBookSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort("net.minecraft.stats.ServerRecipeBook")
public final class RecipeBook {

    private static final Logger log = LoggerFactory.getLogger(RecipeBook.class);

    /** 바닐라 RecipeBookType 순서(CRAFTING·FURNACE·BLAST_FURNACE·SMOKER)와 NBT 키. */
    public static final int TYPES = 4;
    private static final String[][] KEYS = {
            {"isGuiOpen", "isFilteringCraftable"},
            {"isFurnaceGuiOpen", "isFurnaceFilteringCraftable"},
            {"isBlastingFurnaceGuiOpen", "isBlastingFurnaceFilteringCraftable"},
            {"isSmokerGuiOpen", "isSmokerFilteringCraftable"}};

    private final Set<ResourceId> known = new HashSet<>();
    private final Set<ResourceId> highlight = new HashSet<>();
    private final boolean[] open = new boolean[TYPES];
    private final boolean[] filtering = new boolean[TYPES];

    public synchronized boolean contains(ResourceId id) { return known.contains(id); }

    /** 레시피 북에 있는 레시피 전부(바닐라 RecipeBook.known). */
    public synchronized List<ResourceId> knownRecipes() { return List.copyOf(known); }

    public synchronized boolean willHighlight(ResourceId id) { return highlight.contains(id); }

    public synchronized boolean isOpen(int type) { return open[type]; }

    public synchronized boolean isFiltering(int type) { return filtering[type]; }

    /** 바닐라 setBookSetting(recipe_book_change_settings). 범위 밖 타입은 무시. */
    public synchronized void setBookSetting(int type, boolean isOpen, boolean isFiltering) {
        if (type < 0 || type >= TYPES) return;
        open[type] = isOpen;
        filtering[type] = isFiltering;
    }

    /** 강조 목록 사본. */
    public synchronized List<ResourceId> highlighted() { return List.copyOf(highlight); }

    /** 바닐라 RecipeBook.addHighlight. */
    public synchronized void addHighlight(ResourceId id) { highlight.add(id); }

    /** 바닐라 removeHighlight(recipe_book_seen_recipe). */
    public synchronized void removeHighlight(ResourceId id) { highlight.remove(id); }

    /** 책 설정(바닐라 sendInitialRecipeBook 의 앞부분). */
    public synchronized RecipeBookSettings settingsPacket() { return new RecipeBookSettings(settings()); }

    /** 바닐라 sendInitialRecipeBook 의 뒷부분: 아는 레시피 전부를 새로 채운다(알림 없음, 강조는 남은 것만). */
    public synchronized RecipeBookAdd initialPacket(RecipeManager recipes) {
        List<RecipeDisplays.Entry> entries = new ArrayList<>(known.size());
        for (ResourceId id : known) {
            var e = recipes.displayOf(id);
            if (e != null) entries.add(e);
        }
        return add(entries, recipes, e -> highlight.contains(e.recipe()) ? 2 : 0, true);
    }

    /** 바닐라 addRecipes 의 패킷: 방금 배운 것의 표시(알림·강조). 표시가 하나도 없으면 null. */
    public synchronized RecipeBookAdd addPacket(List<ResourceId> added, RecipeManager recipes) {
        List<RecipeDisplays.Entry> entries = new ArrayList<>(added.size());
        for (ResourceId id : added) {
            var e = recipes.displayOf(id);
            if (e != null) entries.add(e);
        }
        return entries.isEmpty() ? null : add(entries, recipes, e -> (e.showNotification() ? 1 : 0) | 2, false);
    }

    /** 바닐라 removeRecipes 의 패킷: 잊은 것의 표시 번호. 하나도 없으면 null. */
    public static RecipeBookRemove removePacket(List<ResourceId> removed, RecipeManager recipes) {
        int[] ids = removed.stream().map(recipes::displayOf).filter(java.util.Objects::nonNull).mapToInt(RecipeDisplays.Entry::id).toArray();
        return ids.length == 0 ? null : new RecipeBookRemove(ids);
    }

    private static RecipeBookAdd add(List<RecipeDisplays.Entry> entries, RecipeManager recipes,
                                     java.util.function.ToIntFunction<RecipeDisplays.Entry> flags, boolean replace) {
        ByteBuf buf = Unpooled.buffer();
        Types.writeVarInt(buf, entries.size());
        for (var e : entries) {
            e.write(buf, recipes.context());
            buf.writeByte(flags.applyAsInt(e));
        }
        buf.writeBoolean(replace);
        byte[] body = new byte[buf.readableBytes()];
        buf.readBytes(body);
        buf.release();
        return new RecipeBookAdd(body);
    }

    /**
     * 바닐라 ServerRecipeBook.addRecipes — 모르는 일반 레시피만 배우고 강조한다(특수 레시피 제외).
     * @return 새로 배운 id(비었으면 패킷을 보내지 않는다)
     */
    public synchronized List<ResourceId> addRecipes(Collection<ResourceId> ids, RecipeManager recipes) { return addRecipes(ids, recipes, id -> true); }

    /** Paper: 레시피마다 PlayerRecipeDiscoverEvent 를 묻고(allow), 막으면 그 레시피만 건너뛴다. */
    public synchronized List<ResourceId> addRecipes(Collection<ResourceId> ids, RecipeManager recipes, java.util.function.Predicate<ResourceId> allow) {
        List<ResourceId> added = new ArrayList<>();
        for (ResourceId id : ids) {
            Recipe r = recipes.recipe(id);
            if (r == null || known.contains(id) || r instanceof Recipe.Special || !allow.test(id)) continue;
            known.add(id);
            highlight.add(id);
            added.add(id);
        }
        return added;
    }

    /** 바닐라 removeRecipes — 아는 것만 잊는다. */
    public synchronized List<ResourceId> removeRecipes(Collection<ResourceId> ids) {
        List<ResourceId> removed = new ArrayList<>();
        for (ResourceId id : ids) {
            if (known.remove(id)) {
                highlight.remove(id);
                removed.add(id);
            }
        }
        return removed;
    }

    private boolean[] settings() {
        boolean[] s = new boolean[TYPES * 2];
        for (int t = 0; t < TYPES; t++) {
            s[t * 2] = open[t];
            s[t * 2 + 1] = filtering[t];
        }
        return s;
    }

    /** 바닐라 toNbt — 플레이어 NBT 의 recipeBook. */
    public synchronized NbtCompound save() {
        NbtCompound tag = new NbtCompound();
        for (int t = 0; t < TYPES; t++) {
            if (open[t]) tag.putBoolean(KEYS[t][0], true);        // 1.21.5+ 는 거짓이면 적지 않는다
            if (filtering[t]) tag.putBoolean(KEYS[t][1], true);
        }
        tag.putList("recipes", ids(known));
        tag.putList("toBeDisplayed", ids(highlight));
        return tag;
    }

    private static NbtList ids(Set<ResourceId> set) {
        NbtList list = new NbtList(NbtIo.TAG_STRING);
        for (ResourceId id : set) list.add(id.toString());
        return list;
    }

    /**
     * 바닐라 fromNbt — 지금 레시피 매니저에 없는 레시피는 오류를 남기고 버린다.
     * recipes 가 null(데이터 팩 없이 뜬 서버)이면 검사 없이 그대로 둔다(저장 때 잃지 않게).
     */
    public synchronized void load(NbtCompound tag, RecipeManager recipes) {
        known.clear();
        highlight.clear();
        merge(tag, recipes);
    }

    /** 바닐라 ServerRecipeBook.fromNbt 그대로 — 아는 레시피를 지우지 않고 더한다(Paper loadData 로 살아 있는 플레이어에 다시 읽을 때). */
    public synchronized void merge(NbtCompound tag, RecipeManager recipes) {
        for (int t = 0; t < TYPES; t++) {
            open[t] = tag.getBoolean(KEYS[t][0]);
            filtering[t] = tag.getBoolean(KEYS[t][1]);
        }
        read(tag, "recipes", known, recipes);
        read(tag, "toBeDisplayed", highlight, recipes);
    }

    private static void read(NbtCompound tag, String key, Set<ResourceId> into, RecipeManager recipes) {
        if (!(tag.tags().get(key) instanceof NbtList list)) return;
        for (Object o : list.items()) {
            if (!(o instanceof String s)) continue;
            ResourceId id = ResourceId.tryParse(s);
            if (id == null) {
                log.error("Tried to load improperly formatted recipe: {} removed now.", s);
            } else if (recipes != null && recipes.recipe(id) == null) {
                log.error("Tried to load unrecognized recipe: ResourceKey[minecraft:recipe / {}] removed now.", id);   // 1.21.3 은 ResourceKey 를 찍는다
            } else {
                into.add(id);
            }
        }
    }
}
