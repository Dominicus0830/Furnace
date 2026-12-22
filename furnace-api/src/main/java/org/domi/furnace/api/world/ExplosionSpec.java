// 폭발 하나(World#explodeNow). ExplosionSpec.at(x, y, z, 4f).fire(true).rules(...) 처럼 만든다(불변).
package org.domi.furnace.api.world;

import java.util.Objects;
import org.domi.furnace.api.entity.Entity;

/**
 * @param power         폭발 반경(TNT 4)
 * @param interaction   블록과 어울리는 방식(기본 STANDARD — 블록을 부수고 전리품 감쇠 없음)
 * @param source        원인 엔티티(null 가능, 이 월드의 엔티티·플레이어)
 * @param excludeSource 원인 엔티티는 피해를 받지 않는가
 * @param rules         규칙 덮어쓰기(null 이면 바닐라 그대로)
 */
public record ExplosionSpec(double x, double y, double z, float power, boolean fire, ExplosionInteraction interaction,
                            Entity source, boolean excludeSource, ExplosionRules rules) {

    public ExplosionSpec {
        Objects.requireNonNull(interaction, "interaction");
    }

    public static ExplosionSpec at(double x, double y, double z, float power) {
        return new ExplosionSpec(x, y, z, power, false, ExplosionInteraction.STANDARD, null, true, null);
    }

    public ExplosionSpec fire(boolean fire) { return new ExplosionSpec(x, y, z, power, fire, interaction, source, excludeSource, rules); }

    public ExplosionSpec interaction(ExplosionInteraction i) { return new ExplosionSpec(x, y, z, power, fire, i, source, excludeSource, rules); }

    public ExplosionSpec source(Entity source, boolean excludeSource) { return new ExplosionSpec(x, y, z, power, fire, interaction, source, excludeSource, rules); }

    public ExplosionSpec rules(ExplosionRules rules) { return new ExplosionSpec(x, y, z, power, fire, interaction, source, excludeSource, rules); }
}
