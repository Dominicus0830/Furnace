// 엔티티를 움직인 쪽(바닐라 MoverType 과 같은 차례).
package org.domi.furnace.api.entity.custom;

/** {@link CustomEntityBehavior#move} 가 받는 값: 스스로, 플레이어 조작, 피스톤, 셜커 상자, 셜커. */
public enum MoverType { SELF, PLAYER, PISTON, SHULKER_BOX, SHULKER }
