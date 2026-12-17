package org.domi.furnace.api.entity;

import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;

/** 표시 엔티티(블록·아이템·글자 표시)와 상호작용 엔티티의 값(Paper CraftDisplay 계열). */
public interface DisplayState extends EntityState {

    // ---- 공통(Display)

    /** 이동 3·왼쪽 회전 4(x y z w)·크기 3·오른쪽 회전 4 를 이어 붙인 14개 값. */
    default float[] displayTransformation() { throw new UnsupportedOperationException("displayTransformation"); }

    default void setDisplayTransformation(float[] values) { throw new UnsupportedOperationException("setDisplayTransformation"); }

    /** 4×4 행렬(행 우선 16개)을 이동·회전·크기로 풀어 넣는다(바닐라 Transformation(Matrix4f)). */
    default void setDisplayTransformationMatrix(float[] rowMajor) { throw new UnsupportedOperationException("setDisplayTransformationMatrix"); }

    /** 고정 0·세로 1·가로 2·가운데 3. */
    default int displayBillboard() { throw new UnsupportedOperationException("displayBillboard"); }

    default void setDisplayBillboard(int billboard) { throw new UnsupportedOperationException("setDisplayBillboard"); }

    /** 밝기 덮어쓰기: block << 4 | sky << 20, 없으면 -1. */
    default int displayBrightness() { throw new UnsupportedOperationException("displayBrightness"); }

    default void setDisplayBrightness(int packed) { throw new UnsupportedOperationException("setDisplayBrightness"); }

    default float displayViewRange() { throw new UnsupportedOperationException("displayViewRange"); }

    default void setDisplayViewRange(float range) { throw new UnsupportedOperationException("setDisplayViewRange"); }

    default float displayShadowRadius() { throw new UnsupportedOperationException("displayShadowRadius"); }

    default void setDisplayShadowRadius(float radius) { throw new UnsupportedOperationException("setDisplayShadowRadius"); }

    default float displayShadowStrength() { throw new UnsupportedOperationException("displayShadowStrength"); }

    default void setDisplayShadowStrength(float strength) { throw new UnsupportedOperationException("setDisplayShadowStrength"); }

    default float displayWidth() { throw new UnsupportedOperationException("displayWidth"); }

    default void setDisplayWidth(float width) { throw new UnsupportedOperationException("setDisplayWidth"); }

    default float displayHeight() { throw new UnsupportedOperationException("displayHeight"); }

    default void setDisplayHeight(float height) { throw new UnsupportedOperationException("setDisplayHeight"); }

    /** 빛남 색 덮어쓰기(ARGB), 없으면 -1. */
    default int displayGlow() { throw new UnsupportedOperationException("displayGlow"); }

    default void setDisplayGlow(int argb) { throw new UnsupportedOperationException("setDisplayGlow"); }

    default int displayInterpolationDelay() { throw new UnsupportedOperationException("displayInterpolationDelay"); }

    default void setDisplayInterpolationDelay(int ticks) { throw new UnsupportedOperationException("setDisplayInterpolationDelay"); }

    default int displayInterpolationDuration() { throw new UnsupportedOperationException("displayInterpolationDuration"); }

    default void setDisplayInterpolationDuration(int ticks) { throw new UnsupportedOperationException("setDisplayInterpolationDuration"); }

    default int displayTeleportDuration() { throw new UnsupportedOperationException("displayTeleportDuration"); }

    default void setDisplayTeleportDuration(int ticks) { throw new UnsupportedOperationException("setDisplayTeleportDuration"); }

    // ---- 블록 표시

    default BlockData blockDisplayBlock() { throw new UnsupportedOperationException("blockDisplayBlock"); }

    default void setBlockDisplayBlock(BlockData block) { throw new UnsupportedOperationException("setBlockDisplayBlock"); }

    // ---- 아이템 표시

    default ItemStack itemDisplayItem() { throw new UnsupportedOperationException("itemDisplayItem"); }

    default void setItemDisplayItem(ItemStack stack) { throw new UnsupportedOperationException("setItemDisplayItem"); }

    /** ItemDisplayContext 번호(NONE 0 … FIXED 8). */
    default int itemDisplayTransform() { throw new UnsupportedOperationException("itemDisplayTransform"); }

    default void setItemDisplayTransform(int mode) { throw new UnsupportedOperationException("setItemDisplayTransform"); }

    // ---- 글자 표시

    default Text textDisplayText() { throw new UnsupportedOperationException("textDisplayText"); }

    default void setTextDisplayText(Text text) { throw new UnsupportedOperationException("setTextDisplayText"); }

    default int textDisplayLineWidth() { throw new UnsupportedOperationException("textDisplayLineWidth"); }

    default void setTextDisplayLineWidth(int width) { throw new UnsupportedOperationException("setTextDisplayLineWidth"); }

    /** 배경색(ARGB). */
    default int textDisplayBackground() { throw new UnsupportedOperationException("textDisplayBackground"); }

    default void setTextDisplayBackground(int argb) { throw new UnsupportedOperationException("setTextDisplayBackground"); }

    default byte textDisplayOpacity() { throw new UnsupportedOperationException("textDisplayOpacity"); }

    default void setTextDisplayOpacity(byte opacity) { throw new UnsupportedOperationException("setTextDisplayOpacity"); }

    /** 서식 비트: 1 그림자·2 투과·4 기본 배경·8 왼쪽·16 오른쪽. */
    default byte textDisplayFlags() { throw new UnsupportedOperationException("textDisplayFlags"); }

    default void setTextDisplayFlags(byte flags) { throw new UnsupportedOperationException("setTextDisplayFlags"); }

    // ---- 상호작용 엔티티

    default float interactionWidth() { throw new UnsupportedOperationException("interactionWidth"); }

    default void setInteractionWidth(float width) { throw new UnsupportedOperationException("setInteractionWidth"); }

    default float interactionHeight() { throw new UnsupportedOperationException("interactionHeight"); }

    default void setInteractionHeight(float height) { throw new UnsupportedOperationException("setInteractionHeight"); }

    default boolean interactionResponsive() { throw new UnsupportedOperationException("interactionResponsive"); }

    default void setInteractionResponsive(boolean response) { throw new UnsupportedOperationException("setInteractionResponsive"); }

    /** 마지막으로 때린 플레이어(없으면 null). */
    default java.util.UUID interactionLastAttackPlayer() { throw new UnsupportedOperationException("interactionLastAttackPlayer"); }

    default long interactionLastAttackTime() { throw new UnsupportedOperationException("interactionLastAttackTime"); }

    default java.util.UUID interactionLastInteractionPlayer() { throw new UnsupportedOperationException("interactionLastInteractionPlayer"); }

    default long interactionLastInteractionTime() { throw new UnsupportedOperationException("interactionLastInteractionTime"); }
}
