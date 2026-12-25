// Furnace.gameRules(): 바닐라·플러그인 게임 규칙. 플러그인 규칙은 /gamerule 아래에 붙고(접속자에게 트리를 다시 보낸다),
// 플러그인이 꺼지면 떨어진다(값은 level.dat 에 남는다). 규칙 종류는 서버에 하나이고 값은 월드마다다 — 여기서 읽기는 주 오버월드, 쓰기는 모든 월드.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.GameRule;
import org.domi.furnace.api.world.GameRuleRegistry;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.command.builtin.WorldCommands;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.world.GameRules;

final class GameRuleRegistryImpl implements GameRuleRegistry {

    private final PluginHost host;

    GameRuleRegistryImpl(PluginHost host) { this.host = host; }

    private ServerCore core() { return host.core(); }

    private GameRules rules() { return core().gameRules(); }

    @Override
    public GameRule<Boolean> registerBoolean(FurnacePlugin owner, String name, boolean defaultValue) {
        register(owner, new GameRules.Rule(qualify(owner, name), GameRules.Type.BOOLEAN, defaultValue ? 1 : 0, 0, 1));
        return GameRule.bool(qualify(owner, name));
    }

    @Override
    public GameRule<Integer> registerInt(FurnacePlugin owner, String name, int defaultValue, int min, int max) {
        if (min > max) throw new IllegalArgumentException("min > max: " + min + " > " + max);
        register(owner, new GameRules.Rule(qualify(owner, name), GameRules.Type.INTEGER, defaultValue, min, max));
        return GameRule.integer(qualify(owner, name));
    }

    /** "이름" 이면 자기 namespace 를 붙이고, "ns:이름" 이면 ns 가 자기 것인지 본다. */
    private static String qualify(FurnacePlugin owner, String name) {
        java.util.Objects.requireNonNull(owner, "owner");
        String ns = owner.description().namespace();
        if (name.indexOf(':') < 0) return ns + ":" + name;
        if (!name.startsWith(ns + ":")) throw new IllegalArgumentException("the rule name namespace must be your own plugin namespace (" + ns + "): " + name);
        return name;
    }

    private synchronized void register(FurnacePlugin owner, GameRules.Rule rule) {
        synchronized (rules()) {   // 그 사이 붙는 월드가 빠지지 않게(ServerCore.attachState)
            rules().register(owner.name(), rule);
            for (var w : core().worlds()) if (w.gameRules() != null && w.gameRules() != rules()) w.gameRules().adoptCustom(rules());
        }
        WorldCommands.addGameRule(core().commands().getDispatcher(), rule);
        resend();
    }

    /** 그 플러그인의 규칙을 뗀다(꺼질 때). */
    synchronized void unregisterAll(FurnacePlugin owner) {
        List<GameRules.Rule> removed;
        synchronized (rules()) {
            removed = rules().unregisterOwner(owner.name());
            for (var w : core().worlds()) if (w.gameRules() != null && w.gameRules() != rules()) w.gameRules().unregisterOwner(owner.name());
        }
        if (removed.isEmpty()) return;
        for (GameRules.Rule r : removed) WorldCommands.removeGameRule(core().commands().getDispatcher(), r.name());
        resend();
    }

    private void resend() {
        for (Player p : core().players()) core().commands().sendCommands(p);
    }

    static GameRules.Rule require(GameRules rules, GameRule<?> rule) {
        GameRules.Rule r = rules.rule(rule.name());
        if (r == null || !r.available()) throw new IllegalArgumentException("no such game rule: " + rule.name());
        if (r.isBoolean() != (rule.type() == Boolean.class)) throw new IllegalArgumentException("game rule type mismatch: " + rule);
        return r;
    }

    static <T> T value(GameRules rules, GameRule<T> rule) {
        GameRules.Rule r = require(rules, rule);
        int v = rules.raw(r.name());
        return rule.type().cast(r.isBoolean() ? (Object) (v != 0) : (Object) v);
    }

    static int raw(Object value) {
        java.util.Objects.requireNonNull(value, "value");
        return value instanceof Boolean b ? (b ? 1 : 0) : (Integer) value;
    }

    @Override
    public <T> T get(GameRule<T> rule) { return value(rules(), rule); }

    @Override
    public <T> T defaultValue(GameRule<T> rule) {
        GameRules.Rule r = require(rules(), rule);
        return rule.type().cast(r.isBoolean() ? (Object) (r.defaultValue() != 0) : (Object) r.defaultValue());
    }

    @Override
    public <T> void set(GameRule<T> rule, T value) { core().setGameRuleEverywhere(require(rules(), rule).name(), raw(value)); }

    @Override
    public Optional<GameRule<?>> find(String name) {
        GameRules.Rule r = rules().rule(name);
        if (r == null || !r.available()) return Optional.empty();   // 기능이 꺼져 있으면 없는 규칙이다(minecartMaxSpeed)
        return Optional.of(r.isBoolean() ? GameRule.bool(r.name()) : GameRule.integer(r.name()));
    }

    @Override
    public Collection<String> names() {
        List<String> out = new ArrayList<>();
        for (GameRules.Rule r : GameRules.RULES.values()) if (r.available()) out.add(r.name());
        for (GameRules.Rule r : rules().customRules()) out.add(r.name());
        return out;
    }
}
