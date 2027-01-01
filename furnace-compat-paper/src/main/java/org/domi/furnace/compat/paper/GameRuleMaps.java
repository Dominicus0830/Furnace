package org.domi.furnace.compat.paper;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.GameRules;

/** Paper {@code CraftWorld.getGameRulesNMS}·{@code getGameRuleDefinitions} 의 표(월드의 켜진 기능에 따른 규칙). CraftWorld 안에 두면 익명 클래스 번호가 Paper 와 겹쳐 밖에 둔다. */
public final class GameRuleMaps {

    private GameRuleMaps() {}

    public static Map<String, GameRules.Key<?>> keys(GameRules rules) {
        Map<String, GameRules.Key<?>> out = new HashMap<>();
        rules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) { out.put(key.getId(), key); }
        });
        return out;
    }

    public static Map<String, GameRules.Type<?>> types(GameRules rules) {
        Map<String, GameRules.Type<?>> out = new HashMap<>();
        rules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) { out.put(key.getId(), type); }
        });
        return out;
    }
}
