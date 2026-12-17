package net.minecraft.stats;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.compat.paper.Compat;

/**
 * 플레이어 레시피 책 보기(Mojang 이름 shim, 12-17): 발견한 레시피는 서버 플레이어가 가진다 — 읽기·추가·제거를 그 길로 보낸다.
 * 서버의 추가·제거는 주인 스레드에서 비동기로 도니 Paper 처럼 바로 수를 돌려주도록 주인 스레드로 넘겨 처리하고 기다린다(코디네이터 확정, 도미니코 위임).
 * 서버가 클라이언트에 알리므로 {@code sendInitialRecipeBook} 은 할 일이 없다.
 * <p>Paper 와 다른 점: 책 설정(열림·필터)·강조 표시·NBT 저장은 아직 없다(Paper 몸통을 그대로 부른다).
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

    public void sendInitialRecipeBook(ServerPlayer player) { }
}
