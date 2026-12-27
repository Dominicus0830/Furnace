package org.domi.furnace.compat.paper;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.GameRules;

/** Paper {@code CraftWorld.getGameRulesNMS}·{@code getGameRuleDefinitions} 의 표(한 번 만든다). CraftWorld 안에 두면 익명 클래스 번호가 Paper 와 겹쳐 밖에 둔다. */
public final class GameRuleMaps {

    private GameRuleMaps() {}

    private static Map<String, GameRules.Key<?>> keys;
    private static Map<String, GameRules.Type<?>> types;

    public static synchronized Map<String, GameRules.Key<?>> keys() {
        if (keys == null) {
            Map<String, GameRules.Key<?>> out = new HashMap<>();
            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override
                public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) { out.put(key.getId(), key); }
            });
            keys = out;
        }
        return keys;
    }

    public static synchronized Map<String, GameRules.Type<?>> types() {
        if (types == null) {
            Map<String, GameRules.Type<?>> out = new HashMap<>();
            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override
                public <T extends GameRules.Value<T>> void visit(GameRules.Key<T> key, GameRules.Type<T> type) { out.put(key.getId(), type); }
            });
            types = out;
        }
        return types;
    }
}
