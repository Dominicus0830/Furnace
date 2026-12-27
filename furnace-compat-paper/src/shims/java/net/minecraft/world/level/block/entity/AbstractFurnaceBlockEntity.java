package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 바닐라 AbstractFurnaceBlockEntity(Mojang 이름 shim, N2b-6). 플러그인이 종류별 클래스로 가르는 {@code instanceof} 와 형변환이 돌게 하는 계층 자리다 —
 * 종류별 필드·메서드(컨테이너·틱 등)는 두지 않았고 저장은 {@link BlockEntity} 가 서버의 NBT 로 한다.
 */
class AbstractFurnaceBlockEntity {

    /** Paper getFuel 이 처음 불릴 때 한 번 만드는 연료 표(다 채운 뒤에 놓으므로 여러 스레드가 같이 만들어도 값이 같다). */
    private static volatile java.util.Map<net.minecraft.world.item.Item, Integer> cachedBurnDurations;

    protected AbstractFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /**
     * 바닐라 생성자(플러그인의 하위 클래스가 부른다): 받은 레시피 종류를 이 객체가 든다 — {@code recipeType}·{@code quickCheck} 읽기가 그것을 쓴다. 칸·창 숫자·
     * 쓴 레시피·굽는 속도의 처음 값은 월드 밖 블록 엔티티의 처음 값이 Paper 와 같다.
     */
    protected AbstractFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, RecipeType<? extends AbstractCookingRecipe> recipeType) {
        this(type, pos, state);
        furnaceOwn("recipeType", () -> recipeType);
    }
}
