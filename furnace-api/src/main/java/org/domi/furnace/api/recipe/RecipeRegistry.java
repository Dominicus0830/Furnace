// 레시피 레지스트리(Furnace.recipes()). 데이터 팩 레시피와 플러그인 레시피를 한 표로 본다.
// 제작대·2×2 제작·제작기(크래프터)·화로류·석재 절단기·대장장이 작업대가 모두 같은 표를 읽는다. 등록하면 그 칸들에서 바로 맞는다.
//
// 키는 "네임스페이스:이름" 소문자. 플러그인 레시피는 등록한 플러그인이 꺼지면 함께 내려가고, /reload 뒤에도 남는다.
// 바닐라(데이터 팩) 레시피도 remove 할 수 있다. 그 제거는 /reload 뒤에도 유지된다(restore 로 되돌린다).
// 등록·제거는 어느 스레드에서 불러도 된다. 접속자에게는 바뀐 레시피 목록을 곧바로 다시 보낸다.
package org.domi.furnace.api.recipe;

import java.util.Collection;
import java.util.Optional;
import org.domi.furnace.api.plugin.FurnacePlugin;

public interface RecipeRegistry {

    /**
     * 레시피를 올린다. 같은 키가 이미 있으면 IllegalArgumentException(바꾸려면 먼저 remove). 알 수 없는 아이템·태그, 틀린 모양은
     * IllegalArgumentException(서버 상태는 그대로). {@link Recipe.Special} 은 올릴 수 없다.
     * owner 가 꺼지면 이 레시피도 내려간다.
     */
    void register(FurnacePlugin owner, String key, Recipe recipe);

    /**
     * 키의 레시피를 내린다(플러그인·데이터 팩 모두). 있었으면 true. 데이터 팩 레시피를 내리면 /reload 뒤에도 내려간 채로 둔다.
     * 접속자의 레시피 북에서도 잊게 한다.
     */
    boolean remove(String key);

    /** remove 로 내렸던 데이터 팩 레시피를 되돌린다(/reload 를 거치지 않고). 내린 적이 없으면 false. */
    boolean restore(String key);

    /** 키의 레시피(없으면 empty). 데이터 팩의 특수 레시피는 {@link Recipe.Special}. */
    Optional<Recipe> get(String key);

    /** 지금 올라 있는 모든 키(데이터 팩 레시피 뒤에 플러그인 레시피 순). */
    Collection<String> keys();

    /** 이 플러그인이 올린 키. */
    Collection<String> keys(FurnacePlugin owner);

    /** 키가 플러그인 레시피인가(데이터 팩 레시피는 false). */
    boolean isPluginRecipe(String key);

    /**
     * 그 종류의 화로(화로·용광로·훈연기, 모닥불은 CAMPFIRE)가 이 아이템을 구울 레시피가 있는가. 서버 화로가 쓰는 조회와 같다
     * (바닐라 RecipeManager.getRecipeFor). 빈 아이템이나 레시피 데이터 없이 뜬 서버면 거짓.
     */
    default boolean canCook(Recipe.CookingKind kind, org.domi.furnace.api.item.ItemStack input) { return cookingTime(kind, input).isPresent(); }

    /** {@link #canCook} 와 같은 조회로 찾은 레시피의 굽는 시간(틱). 없으면 empty. */
    default java.util.OptionalInt cookingTime(Recipe.CookingKind kind, org.domi.furnace.api.item.ItemStack input) {
        throw new UnsupportedOperationException("cookingTime");
    }

    /**
     * 소유 플러그인 없이 레시피를 올린다(Bukkit addRecipe 처럼 플러그인이 꺼져도 남는다). 검사는 {@link #register} 와 같다.
     */
    default void registerPermanent(String key, Recipe recipe) { throw new UnsupportedOperationException("registerPermanent"); }

    /** 올라 있는 모든 레시피(데이터 팩·플러그인)를 내린다. 접속자에게는 빈 목록을 보낸다. 내려간 데이터 팩 레시피는 {@link #reset} 으로 되돌린다. */
    default void clear() { throw new UnsupportedOperationException("clear"); }

    /** 데이터 팩 레시피를 모두 되돌리고 플러그인 레시피는 모두 내린다(바닐라 처음 상태). */
    default void reset() { throw new UnsupportedOperationException("reset"); }

    /**
     * 제작 칸 결과. result 는 만들어지는 아이템, remaining 은 남는 아이템(빈 병·양동이 같은 것)으로, 바닐라 getRemainingItemsFor 처럼 맞춘 입력(앞뒤 빈 줄·열을 자른 것)의 칸 순서다.
     */
    record CraftMatch(String key, Recipe recipe, org.domi.furnace.api.item.ItemStack result,
                      java.util.List<org.domi.furnace.api.item.ItemStack> remaining) {}

    /**
     * 3×3 칸(앞에서부터 채우고 모자라면 빈 칸)에 맞는 제작대 레시피를 서버 순서대로 찾는다(바닐라 getRecipeFor(CRAFTING)). 없으면 empty.
     * 칸은 9개 이하여야 한다(넘으면 IllegalArgumentException).
     */
    default Optional<CraftMatch> findCrafting(java.util.List<org.domi.furnace.api.item.ItemStack> grid) {
        throw new UnsupportedOperationException("findCrafting");
    }

    /** 접속자 모두에게 지금 레시피 목록을 다시 보낸다(레시피 북 갱신 없이 목록만). */
    default void resend() { throw new UnsupportedOperationException("resend"); }
}
