package org.domi.furnace.api.registry;

import java.util.UUID;

/**
 * 상태 효과가 거는 속성 수정자 한 줄(바닐라 MobEffect.addAttributeModifier 인자).
 *
 * @param attribute 속성 이름("generic.movement_speed", 이름공간 없음 — 서버 속성 표 이름)
 * @param id        수정자 UUID("91aeaa56-376b-4498-935b-2f7f68070635")
 * @param amount    증폭 0 일 때의 양(증폭마다 amount × (증폭+1))
 * @param operation 연산 번호(0 더하기, 1 기본 곱, 2 총 곱)
 */
public record EffectAttributeModifier(String attribute, UUID id, double amount, int operation) {}
