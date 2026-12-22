// 속성 값의 상한 올리기(Paper 에는 spigot.yml 의 몇 개뿐). 아무것도 올리지 않으면 바닐라 범위 그대로다.
package org.domi.furnace.api.entity.attribute;

import org.domi.furnace.api.plugin.FurnacePlugin;

/**
 * 플러그인이 속성의 최댓값을 바닐라보다 크게 둔다. 내릴 수는 없다. 여러 플러그인이 같은 속성을 올리면 가장 큰 값을 쓰고,
 * 플러그인이 꺼지면 그 몫이 빠진다. 값은 다음에 그 속성을 다시 계산할 때부터 적용된다. 클라이언트는 자기 쪽에서 바닐라 상한으로
 * 자르므로(최대 체력 1024 등) 화면 표시와 클라이언트가 직접 계산하는 값(이동 속도 등)은 바닐라 상한을 넘지 않는다. 아무 스레드.
 */
public interface AttributeLimits {

    /** 그 속성의 상한을 올린다. 바닐라 상한 이하면 올린 것이 없는 것과 같다. 유한한 수여야 한다. */
    void raise(FurnacePlugin plugin, Attribute attribute, double max);

    /** 이 플러그인이 올린 몫을 뺀다. */
    void reset(FurnacePlugin plugin, Attribute attribute);

    /** 지금 적용되는 상한. */
    double max(Attribute attribute);
}
