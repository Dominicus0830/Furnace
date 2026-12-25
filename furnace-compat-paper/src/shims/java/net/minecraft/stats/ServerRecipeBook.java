package net.minecraft.stats;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.compat.paper.Compat;

/**
 * 플레이어 레시피 책 보기(Mojang 이름 shim, 12-17): 발견한 레시피는 서버 플레이어가 가진다 — 읽기·추가·제거를 그 길로 보낸다.
 * 서버의 추가·제거는 주인 스레드에서 비동기로 도니 Paper 처럼 바로 수를 돌려주도록 주인 스레드로 넘겨 처리하고 기다린다(코디네이터 확정, 도미니코 위임).
 * 서버가 클라이언트에 알리므로 {@code sendInitialRecipeBook} 은 할 일이 없다.
 * 책 설정(열림·필터)·강조 표시·NBT 도 서버 레시피 책의 것이고, {@code known}·{@code highlight} 칸은 그 산 보기다.
 */
class ServerRecipeBook {

    /** 이 책이 비추는 서버 플레이어. 플러그인이 만든 책이면 null 이고 제 칸(설정·발견·강조)을 쓴다. */
    private final UUID owner;
    private final java.util.Set<ResourceKey<Recipe<?>>> ownKnown, ownHighlight;

    /** 바닐라 생성자: 서버 플레이어와 이어지지 않은 제 책. */
    public ServerRecipeBook(ServerRecipeBook.DisplayResolver displays) {
        super();
        this.owner = null;
        this.ownKnown = new java.util.LinkedHashSet<>();
        this.ownHighlight = new java.util.LinkedHashSet<>();
    }

    /** 호환 모듈 전용. */
    public ServerRecipeBook(UUID owner) {
        super(org.domi.furnace.compat.nms.ShimCtor.TAG);
        this.owner = java.util.Objects.requireNonNull(owner, "owner");
        this.ownKnown = this.ownHighlight = null;
    }

    private Player handle() { return owner == null ? null : Compat.furnace().player(owner); }

    private static List<String> keys(Collection<RecipeHolder<?>> recipes) {
        List<String> out = new ArrayList<>(recipes.size());
        for (RecipeHolder<?> holder : recipes) out.add(id(holder.id()));
        return out;
    }

    private static String id(ResourceKey<Recipe<?>> key) { return key.location().toString(); }

    private static int await(CompletableFuture<Integer> future) {
        try {
            return future.get(10, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.util.concurrent.TimeoutException e) {
            throw new IllegalStateException("recipe book update timed out", e);
        }
    }

    public int addRecipes(Collection<RecipeHolder<?>> recipes, ServerPlayer player) {
        Player p = player.furnaceDetached() ? null : Compat.furnace().player(player.getUUID());
        return p == null ? 0 : await(p.discoverRecipes(keys(recipes)));
    }

    public int removeRecipes(Collection<RecipeHolder<?>> recipes, ServerPlayer player) {
        Player p = player.furnaceDetached() ? null : Compat.furnace().player(player.getUUID());
        return p == null ? 0 : await(p.undiscoverRecipes(keys(recipes)));
    }

    /** 바닐라 add·remove: 알림 없이 목록만 바꾸는 자리지만, 서버 책은 한 길뿐이라 발견·잊기로 간다. */
    public void add(ResourceKey<Recipe<?>> key) { furnaceKnown().add(key); }

    public void remove(ResourceKey<Recipe<?>> key) {
        furnaceKnown().remove(key);
        furnaceHighlight().remove(key);
    }

    public boolean contains(ResourceKey<Recipe<?>> key) {
        if (owner == null) return ownKnown.contains(key);
        Player p = handle();
        return p != null && p.hasDiscoveredRecipe(id(key));
    }

    /** 바닐라 {@code known}: 발견한 레시피 번호의 산 집합 보기(넣기·빼기는 발견·잊기와 같다). */
    public java.util.Set<ResourceKey<Recipe<?>>> furnaceKnown() {
        return owner == null ? ownKnown : new KeyView(false);
    }

    /** 바닐라 {@code highlight}: 강조 중인 레시피 번호의 산 집합 보기. */
    public java.util.Set<ResourceKey<Recipe<?>>> furnaceHighlight() {
        return owner == null ? ownHighlight : new KeyView(true);
    }

    private final class KeyView extends java.util.AbstractSet<ResourceKey<Recipe<?>>> {
        private final boolean highlight;

        KeyView(boolean highlight) { this.highlight = highlight; }

        private java.util.Set<String> keys() {
            Player p = handle();
            if (p == null) return java.util.Set.of();
            return highlight ? p.recipeHighlights() : p.discoveredRecipes();
        }

        @Override public int size() { return keys().size(); }

        @Override public boolean contains(Object o) { return o instanceof ResourceKey<?> key && key.isFor(Registries.RECIPE) && keys().contains(key.location().toString()); }

        @Override public java.util.Iterator<ResourceKey<Recipe<?>>> iterator() {
            java.util.Iterator<String> it = new ArrayList<>(keys()).iterator();
            return new java.util.Iterator<>() {
                @Override public boolean hasNext() { return it.hasNext(); }
                @Override public ResourceKey<Recipe<?>> next() { return ResourceKey.create(Registries.RECIPE, ResourceLocation.parse(it.next())); }
            };
        }

        @Override public boolean add(ResourceKey<Recipe<?>> key) {
            Player p = handle();
            if (p == null) return false;
            String id = id(key);
            if (highlight) {
                boolean had = p.recipeWillHighlight(id);
                p.addRecipeHighlight(id);
                return !had;
            }
            return await(p.discoverRecipes(List.of(id))) > 0;
        }

        @Override public boolean remove(Object o) {
            Player p = handle();
            if (p == null || !(o instanceof ResourceKey<?> key)) return false;
            String id = key.location().toString();
            if (highlight) {
                boolean had = p.recipeWillHighlight(id);
                p.removeRecipeHighlight(id);
                return had;
            }
            return await(p.undiscoverRecipes(List.of(id))) > 0;
        }
    }

    private static int index(RecipeBookType type) { return type.ordinal(); }

    public boolean isOpen(RecipeBookType type) {
        if (owner == null) return furnaceOwnSettings().isOpen(type);
        Player p = handle(); return p != null && p.recipeBookOpen(index(type));
    }

    public boolean isFiltering(RecipeBookType type) {
        if (owner == null) return furnaceOwnSettings().isFiltering(type);
        Player p = handle(); return p != null && p.recipeBookFiltering(index(type));
    }

    public void setBookSetting(RecipeBookType type, boolean open, boolean filtering) {
        if (owner == null) {
            furnaceOwnSettings().setOpen(type, open);
            furnaceOwnSettings().setFiltering(type, filtering);
            return;
        }
        Player p = handle();
        if (p != null) p.setRecipeBookSetting(index(type), open, filtering);
    }

    public void setOpen(RecipeBookType type, boolean open) { setBookSetting(type, open, isFiltering(type)); }

    public void setFiltering(RecipeBookType type, boolean filtering) { setBookSetting(type, isOpen(type), filtering); }

    public RecipeBookSettings getBookSettings() {
        RecipeBookSettings settings = new RecipeBookSettings();
        for (RecipeBookType type : RecipeBookType.values()) {
            settings.setOpen(type, isOpen(type));
            settings.setFiltering(type, isFiltering(type));
        }
        return settings;
    }

    public void setBookSettings(RecipeBookSettings settings) {
        for (RecipeBookType type : RecipeBookType.values()) setBookSetting(type, settings.isOpen(type), settings.isFiltering(type));
    }

    public void removeHighlight(ResourceKey<Recipe<?>> key) { furnaceHighlight().remove(key); }

    public CompoundTag toNbt() {
        if (owner == null) {
            CompoundTag tag = new CompoundTag();
            furnaceOwnSettings().write(tag);
            tag.put("recipes", names(ownKnown));
            tag.put("toBeDisplayed", names(ownHighlight));
            return tag;
        }
        Player p = handle();
        return p == null ? new CompoundTag() : CompoundTag.fromFurnace(p.recipeBookNbt());
    }

    private static net.minecraft.nbt.ListTag names(java.util.Set<ResourceKey<Recipe<?>>> keys) {
        var list = new net.minecraft.nbt.ListTag();
        for (var k : keys) list.add(net.minecraft.nbt.StringTag.valueOf(id(k)));
        return list;
    }

    private static void load(net.minecraft.nbt.ListTag list, java.util.Set<ResourceKey<Recipe<?>>> into, java.util.function.Predicate<ResourceKey<Recipe<?>>> valid) {
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(list.getString(i));
            ResourceKey<Recipe<?>> key = id == null ? null : ResourceKey.create(Registries.RECIPE, id);
            if (key != null && valid.test(key)) into.add(key);
            else org.slf4j.LoggerFactory.getLogger(ServerRecipeBook.class).error("Tried to load {} recipe: {} removed now.", id == null ? "improperly formatted" : "unrecognized", list.getString(i));
        }
    }

    public void fromNbt(CompoundTag tag, java.util.function.Predicate<ResourceKey<Recipe<?>>> valid) {
        if (owner == null) {
            setBookSettings(RecipeBookSettings.read(tag));
            load(tag.getList("recipes", 8), ownKnown, valid);
            load(tag.getList("toBeDisplayed", 8), ownHighlight, valid);
            return;
        }
        Player p = handle();
        if (p != null) p.loadRecipeBookNbt(tag.furnace());
    }

    public void sendInitialRecipeBook(ServerPlayer player) { }

    /** 바닐라 copyOverData(되살아날 때): 다른 책의 설정·발견·강조를 옮긴다. 같은 서버 책을 보는 두 보기면 할 일이 없다. */
    public void copyOverData(ServerRecipeBook other) {
        if (owner != null && owner.equals(other.owner)) return;
        java.util.Set<ResourceKey<Recipe<?>>> known = furnaceKnown(), highlight = furnaceHighlight();
        for (var k : new ArrayList<>(known)) known.remove(k);
        for (var k : new ArrayList<>(highlight)) highlight.remove(k);
        setBookSettings(other.getBookSettings());
        known.addAll(other.furnaceKnown());
        highlight.addAll(other.furnaceHighlight());
    }
}
