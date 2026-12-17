package net.minecraft.stats;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.compat.paper.Compat;

/**
 * 플레이어 레시피 책 보기(Mojang 이름 shim, 12-17): 발견한 레시피는 서버 플레이어가 가진다 — 읽기·추가·제거를 그 길로 보낸다.
 * 서버의 추가·제거는 주인 스레드에서 비동기로 도니 Paper 처럼 바로 수를 돌려주도록 주인 스레드로 넘겨 처리하고 기다린다(코디네이터 확정, 도미니코 위임).
 * 서버가 클라이언트에 알리므로 {@code sendInitialRecipeBook} 은 할 일이 없다.
 * 책 설정(열림·필터)·강조 표시·NBT 도 서버 레시피 책의 것이다. 바닐라 {@code known}·{@code highlight} 필드는 쓰지 않는다.
 * <p>Paper 와 다른 점: {@code known} 필드(공개 집합)는 비어 있다 — 발견 여부는 {@code contains} 로 본다.
 */
class ServerRecipeBook {

    private final UUID owner;

    /** 바닐라 생성자. 주인은 첫 {@code addRecipes}/{@code removeRecipes} 의 플레이어로 정해진다. */
    public ServerRecipeBook() { super(org.domi.furnace.compat.nms.ShimCtor.TAG); this.owner = null; }

    /** 호환 모듈 전용. */
    public ServerRecipeBook(UUID owner) { super(org.domi.furnace.compat.nms.ShimCtor.TAG); this.owner = java.util.Objects.requireNonNull(owner, "owner"); }

    private Player handle() { return owner == null ? null : Compat.furnace().player(owner); }

    private static List<String> keys(Collection<RecipeHolder<?>> recipes) {
        List<String> out = new ArrayList<>(recipes.size());
        for (RecipeHolder<?> holder : recipes) out.add(holder.id().toString());
        return out;
    }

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

    public boolean contains(RecipeHolder<?> recipe) { return contains(recipe.id()); }

    public boolean contains(ResourceLocation id) {
        Player p = handle();
        return p != null && p.hasDiscoveredRecipe(id.toString());
    }

    /** 바닐라 {@code known}: 발견한 레시피 번호의 산 집합 보기(넣기·빼기는 발견·잊기와 같다). */
    public java.util.Set<ResourceLocation> furnaceKnown() {
        return new KeyView(false);
    }

    /** 바닐라 {@code highlight}: 강조 중인 레시피 번호의 산 집합 보기. */
    public java.util.Set<ResourceLocation> furnaceHighlight() {
        return new KeyView(true);
    }

    private final class KeyView extends java.util.AbstractSet<ResourceLocation> {
        private final boolean highlight;

        KeyView(boolean highlight) { this.highlight = highlight; }

        private java.util.Set<String> keys() {
            Player p = handle();
            if (p == null) return java.util.Set.of();
            return highlight ? p.recipeHighlights() : p.discoveredRecipes();
        }

        @Override public int size() { return keys().size(); }

        @Override public boolean contains(Object o) { return o instanceof ResourceLocation id && keys().contains(id.toString()); }

        @Override public java.util.Iterator<ResourceLocation> iterator() {
            java.util.Iterator<String> it = new ArrayList<>(keys()).iterator();
            return new java.util.Iterator<>() {
                @Override public boolean hasNext() { return it.hasNext(); }
                @Override public ResourceLocation next() { return ResourceLocation.parse(it.next()); }
            };
        }

        @Override public boolean add(ResourceLocation id) {
            Player p = handle();
            if (p == null) return false;
            if (highlight) {
                boolean had = p.recipeWillHighlight(id.toString());
                p.addRecipeHighlight(id.toString());
                return !had;
            }
            return await(p.discoverRecipes(List.of(id.toString()))) > 0;
        }

        @Override public boolean remove(Object o) {
            Player p = handle();
            if (p == null || !(o instanceof ResourceLocation id)) return false;
            if (highlight) {
                boolean had = p.recipeWillHighlight(id.toString());
                p.removeRecipeHighlight(id.toString());
                return had;
            }
            return await(p.undiscoverRecipes(List.of(id.toString()))) > 0;
        }
    }

    private static int index(RecipeBookType type) { return type.ordinal(); }

    public boolean isOpen(RecipeBookType type) { Player p = handle(); return p != null && p.recipeBookOpen(index(type)); }

    public boolean isFiltering(RecipeBookType type) { Player p = handle(); return p != null && p.recipeBookFiltering(index(type)); }

    public boolean isFiltering(RecipeBookMenu<?, ?> menu) { return isFiltering(menu.getRecipeBookType()); }

    public void setBookSetting(RecipeBookType type, boolean open, boolean filtering) {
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

    public boolean willHighlight(RecipeHolder<?> recipe) { Player p = handle(); return p != null && p.recipeWillHighlight(recipe.id().toString()); }

    public void addHighlight(RecipeHolder<?> recipe) { Player p = handle(); if (p != null) p.addRecipeHighlight(recipe.id().toString()); }

    public void removeHighlight(RecipeHolder<?> recipe) { Player p = handle(); if (p != null) p.removeRecipeHighlight(recipe.id().toString()); }

    public CompoundTag toNbt() {
        Player p = handle();
        return p == null ? new CompoundTag() : CompoundTag.fromFurnace(p.recipeBookNbt());
    }

    public void fromNbt(CompoundTag tag, net.minecraft.world.item.crafting.RecipeManager recipes) {
        Player p = handle();
        if (p != null) p.loadRecipeBookNbt(tag.furnace());
    }

    public void sendInitialRecipeBook(ServerPlayer player) { }
}
