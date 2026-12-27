package org.bukkit.command;

import org.domi.furnace.compat.i18n.CompatLang;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.command.LegacyCommands;
import org.domi.furnace.compat.paper.CompatCommands;
import org.domi.furnace.compat.paper.UnsupportedFeature;
import org.domi.furnace.compat.thread.PrimaryThread;

/**
 * Bukkit 명령 지도(SimpleCommandMap)를 Furnace 명령 트리 위에 옮긴 것. 올린 명령은 트리에 이름·별칭·"플러그인:이름" 으로 붙고,
 * {@link #getKnownCommands()} 는 트리에 실제로 올라간 이름을 보여 준다(지우면 트리에서도 빠진다).
 *
 * <p>Bukkit 과 다른 점: ① 바닐라 명령과 Furnace 가 직접 올린 다른 플러그인 명령은 이 지도에 없다(getCommand 가 null),
 * ② "fallbackPrefix:이름" 의 접두어는 호출자가 준 값이 아니라 소유 플러그인 이름이다, ③ 이름이 이미 트리에 있으면
 * (바닐라·다른 플러그인) 접두어 형태로만 올라가고 register 가 false 를 돌려준다.
 */
public class SimpleCommandMap implements CommandMap {

    private final Server server;
    /** 트리에 올라간 이름 → 명령. 직접 만지면 안 되는 안쪽 저장소(밖에는 {@link #knownCommands} 뷰가 나간다). */
    private final Map<String, Command> names = new LinkedHashMap<>();
    private final Map<Command, CompatCommands.Attached> attached = new IdentityHashMap<>();
    private final Set<Object> hookedOwners = new java.util.HashSet<>();
    /** Bukkit 의 protected knownCommands — 지우면 트리에서도 빠지고 넣기는 {@link #register} 로만 된다. */
    protected final Map<String, Command> knownCommands = new KnownView();

    public SimpleCommandMap(Server server) { this.server = server; }

    /** Paper: help 명령을 bukkit 이름표에 다시 올린다. */
    public void setFallbackCommands() { register("bukkit", new org.bukkit.command.defaults.HelpCommand()); }

    @Override
    public void registerAll(String fallbackPrefix, List<Command> commands) {
        if (commands != null) for (Command c : commands) register(fallbackPrefix, c);
    }

    @Override
    public boolean register(String fallbackPrefix, Command command) { return register(command.getName(), fallbackPrefix, command); }

    @Override
    public boolean register(String label, String fallbackPrefix, Command command) {
        if (label == null || command == null) throw new IllegalArgumentException("label and command must not be null");
        String lower = label.toLowerCase(Locale.ROOT).trim();
        if (lower.isEmpty() || lower.indexOf(' ') >= 0 || lower.indexOf(':') >= 0) {
            // 공백 든 이름(plugin.yml "ob j:" 등)은 Paper 에서도 칠 수 없는 이름이다 — 플러그인을 실패시키지 않고 건너뛴다
            org.bukkit.plugin.Plugin owner = command instanceof org.bukkit.command.PluginIdentifiableCommand pc ? pc.getPlugin() : null;
            org.slf4j.LoggerFactory.getLogger(owner == null ? "Furnace" : owner.getName())
                    .warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.command-name-skipped", label));
            return false;
        }
        CompatCommands.Attached at;
        synchronized (this) {
            CompatCommands.Attached prev = attached.get(command);
            if (prev != null && !lower.equals(command.getLabel())) return addName(command, prev, lower);
            CompatCommands.Attached old = attached.remove(command);
            if (old != null) {   // 같은 명령을 다시 올린다 — 앞의 등록을 치운다
                forget(command, old);
                command.unregister(this);
            }
            yieldNamesTo(command, lower);
            at = CompatCommands.attach(command, lower);
            attached.put(command, at);
            for (String n : at.names()) names.put(n, command);
            if (hookedOwners.add(at.owner())) {
                at.owner().own(() -> dropOwner(at.owner()));
            }
        }
        boolean registered = at.names().contains(lower);
        // 별칭 중 다른 명령에 막힌 것은 활성 별칭에서 뺀다
        command.getAliases().removeIf(a -> a == null || !at.names().contains(a.toLowerCase(Locale.ROOT).trim()));
        command.setLabel(registered ? lower : at.namespace() + ":" + lower);
        command.register(this);
        return registered;
    }

    /**
     * 이미 올라간 명령을 다른 이름으로 또 올린다 — Bukkit 은 앞 이름을 그대로 두고 이름을 더한다
     * (PlugMan 류가 {@code register(이름)} 뒤 별칭마다 {@code register(별칭)} 을 또 부른다). 본 이름으로 더했으면 그 이름이 라벨이 되고,
     * 이미 올라간 별칭은 Paper 처럼 활성 별칭에서 빠진다.
     */
    private boolean addName(Command command, CompatCommands.Attached at, String lower) {
        String ns = CompatCommands.namespaceOf(command);
        Command prefixed = names.get(ns + ":" + lower);
        if (prefixed != null && prefixed != command) removeName(ns + ":" + lower);
        Command current = names.get(lower);
        if (current != null && current != command && !lower.equals(current.getLabel())) removeName(lower);
        if (names.get(lower) != command) {   // 별칭으로 이미 올라간 이름이면 본 이름으로 올리기만 한다
            java.util.Collection<String> added = CompatCommands.attachExtraName(at, lower);
            for (String n : added) names.putIfAbsent(n, command);
        }
        boolean registered = names.get(lower) == command;
        command.getAliases().removeIf(a -> a == null || names.get(a.toLowerCase(Locale.ROOT).trim()) == command);
        command.setLabel(registered ? lower : ns + ":" + lower);
        command.register(this);
        return registered;
    }

    /**
     * Bukkit 의 이름 규칙: ① 본 이름은 다른 명령이 별칭으로만 잡은 이름을 가져가고, ② "접두어:이름" 은 늘 덮어쓴다.
     * 그래서 올리기 전에 그런 이름을 먼저 비운다(본 이름끼리 겹치면 먼저 온 명령이 지킨다 — Bukkit 과 같다).
     * 이 지도 안의 명령끼리의 규칙이고, 바닐라·Furnace 가 직접 올린 명령과 겹치면 서버 등록소 규칙(접두어 형태로만)이 그대로 쓰인다.
     */
    private void yieldNamesTo(Command command, String label) {
        String ns = CompatCommands.namespaceOf(command);
        Set<String> prefixed = new java.util.LinkedHashSet<>();
        prefixed.add(ns + ":" + label);
        for (String a : command.getAliases()) if (a != null) prefixed.add(ns + ":" + a.toLowerCase(Locale.ROOT).trim());
        for (String key : prefixed) {
            Command current = names.get(key);
            if (current != null && current != command) removeName(key);
        }
        Command current = names.get(label);
        if (current != null && current != command && !label.equals(current.getLabel())) removeName(label);   // 별칭으로만 잡힌 이름
    }

    private void forget(Command command, CompatCommands.Attached at) {
        CompatCommands.detachAll(at);
        names.values().removeIf(c -> c == command);
    }

    /** 플러그인이 꺼졌다 — 그 플러그인이 올린 명령을 지도에서 치운다(트리 쪽은 LegacyCommands 가 이미 치운다). */
    private synchronized void dropOwner(Object owner) {
        hookedOwners.remove(owner);
        for (Iterator<Map.Entry<Command, CompatCommands.Attached>> it = attached.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Command, CompatCommands.Attached> e = it.next();
            if (e.getValue().owner() != owner) continue;
            names.values().removeIf(c -> c == e.getKey());
            e.getKey().unregister(this);
            it.remove();
        }
    }

    @Override
    public synchronized void clearCommands() {
        for (Map.Entry<Command, CompatCommands.Attached> e : new ArrayList<>(attached.entrySet())) {
            CompatCommands.detachAll(e.getValue());
            e.getKey().unregister(this);
        }
        attached.clear();
        names.clear();
    }

    @Override
    public synchronized Command getCommand(String name) { return name == null ? null : names.get(name.toLowerCase(Locale.ROOT)); }

    @Override
    public Map<String, Command> getKnownCommands() { return knownCommands; }

    /** Paper: 알려진 명령 이름들이 가리키는 명령 모음(knownCommands.values()). */
    public java.util.Collection<Command> getCommands() { return java.util.Collections.unmodifiableCollection(knownCommands.values()); }

    /**
     * Paper: commands.yml 의 aliases 를 명령으로 올린다(없는 명령을 가리키거나 공백이 든 이름은 알리고 건너뛴다). 이미 있는 이름은 덮어써서 가장 앞선다.
     * 대상이 비면 그 별칭 이름을 지운다.
     */
    public void registerServerAliases() {
        Map<String, String[]> values = server.getCommandAliases();
        for (Map.Entry<String, String[]> entry : values.entrySet()) {
            String alias = entry.getKey();
            if (alias.contains(" ")) {
                server.getLogger().warning("Could not register alias " + alias + " because it contains illegal characters");
                continue;
            }
            String[] commandStrings = entry.getValue();
            List<String> targets = new ArrayList<>();
            StringBuilder bad = new StringBuilder();
            for (String commandString : commandStrings) {
                String[] commandArgs = commandString.split(" ");
                // Paper 의 knownCommands 에는 바닐라 명령 껍데기도 있다 — 여기는 플러그인 명령만 있으므로 서버 명령 트리도 함께 본다
                boolean known = getCommand(commandArgs[0]) != null || Furnace.server().commands().hasCommand(commandArgs[0].toLowerCase(Locale.ROOT));
                if (!known) {
                    if (bad.length() > 0) bad.append(", ");
                    bad.append(commandString);
                } else {
                    targets.add(commandString);
                }
            }
            if (bad.length() > 0) {
                server.getLogger().warning("Could not register alias " + alias + " because it contains commands that do not exist: " + bad);
                continue;
            }
            if (targets.size() > 0) {
                knownCommands.put(alias.toLowerCase(Locale.ROOT), new FormattedCommandAlias(alias.toLowerCase(Locale.ROOT), targets.toArray(new String[0])));
            } else {
                knownCommands.remove(alias.toLowerCase(Locale.ROOT));
            }
        }
    }

    @Override
    public boolean dispatch(CommandSender sender, String commandLine) throws CommandException {
        // Paper 1.21.1: fix-empty-array-elements-in-command-arguments — StringUtils.split(commandLine, ' '). 빈 칸을 모두 버린다
        // (Spigot 은 String.split(" ") 라서 가운데 빈 칸이 빈 인자가 된다). 플레이어가 친 명령(LegacyCommands.execArgs)과 같은 규칙이다.
        String[] args = LegacyCommands.splitLine(commandLine);
        if (args.length == 0) return false;
        String sentCommandLabel = args[0].toLowerCase(Locale.ROOT);
        Command target = getCommand(sentCommandLabel);
        if (target == null) return false;
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        if (PrimaryThread.isPrimary()) {
            try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
                runTarget(target, sender, sentCommandLabel, rest, commandLine, args);
            }
        } else {
            // 주 스레드가 아니다(region 스레드·비동기). 옛 코드는 주 스레드에서 돈다고 믿으므로 전역으로 넘기고 접수한 것으로 본다(H2 문서 dispatchCommand)
            Furnace.server().scheduler().global().execute(() -> {
                try (PrimaryThread.Scope ignored = PrimaryThread.enter()) {
                    runTarget(target, sender, sentCommandLabel, rest, commandLine, args);
                } catch (RuntimeException e) {
                    java.util.logging.Logger.getLogger("Minecraft").log(Level.SEVERE, e.getMessage(), e.getCause() != null ? e.getCause() : e);
                    sender.sendMessage("§cAn internal error occurred while attempting to perform this command");
                }
            });
        }
        return true;
    }

    private static void runTarget(Command target, CommandSender sender, String label, String[] args, String commandLine, String[] words) {
        try {
            target.execute(sender, label, args);
        } catch (CommandException ex) {
            org.domi.furnace.compat.paper.ServerExceptions.command(target, sender, words, ex);
            throw ex;
        } catch (Throwable ex) {
            org.domi.furnace.compat.paper.ServerExceptions.command(target, sender, words, ex);
            throw new CommandException("Unhandled exception executing '" + commandLine + "' in " + target, ex);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String cmdLine) throws IllegalArgumentException {
        return tabComplete(sender, cmdLine, null);
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String cmdLine, Location location) throws IllegalArgumentException {
        if (sender == null) throw new IllegalArgumentException("Sender cannot be null");
        if (cmdLine == null) throw new IllegalArgumentException("Command line cannot null");
        String[] args = cmdLine.split(" ", -1);
        if (args.length == 0) return null;
        String sentCommandLabel = args[0];
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            String prefix = sender instanceof Player ? "/" : "";
            String lower = cmdLine.toLowerCase(Locale.ROOT);
            List<Map.Entry<String, Command>> snapshot;
            synchronized (this) {
                snapshot = new ArrayList<>(names.entrySet());
            }
            for (Map.Entry<String, Command> entry : snapshot) {
                if (!entry.getValue().testPermissionSilent(sender)) continue;
                if (entry.getKey().toLowerCase(Locale.ROOT).startsWith(lower)) completions.add(prefix + entry.getKey());
            }
            completions.sort(String.CASE_INSENSITIVE_ORDER);
            return completions;
        }
        Command target = getCommand(sentCommandLabel);
        if (target == null) return null;
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        try {
            return location == null ? target.tabComplete(sender, sentCommandLabel, rest) : target.tabComplete(sender, sentCommandLabel, rest, location);
        } catch (CommandException ex) {
            throw ex;
        } catch (Throwable ex) {
            String message = "Unhandled exception executing tab-completer for '" + cmdLine + "' in " + target;
            org.domi.furnace.compat.paper.ServerExceptions.tabComplete(target, sender, args, message, ex);
            throw new CommandException(message, ex);
        }
    }

    /**
     * knownCommands.put: 그 이름을 이 명령으로 트리에 붙인다. 다른 명령이 잡고 있던 이름이면 그 이름만 먼저 뺀다(Bukkit 의 지도 덮어쓰기).
     * "접두어:이름" 은 접두어가 그 명령의 플러그인일 때만 된다 — Furnace 트리는 "플러그인:이름" 을 이름과 함께 붙이므로 이름도 같이 생긴다
     * (그 이름을 바닐라·다른 플러그인이 잡고 있으면 접두어 형태만).
     */
    private synchronized Command putName(String key, Command command) {
        Command current = names.get(key);
        if (current == command) return current;
        String ns = CompatCommands.namespaceOf(command);
        String bare = key;
        int colon = key.indexOf(':');
        if (colon >= 0) {
            if (!key.substring(0, colon).equals(ns)) {
                throw new UnsupportedFeature("SimpleCommandMap#knownCommands.put(" + key + ")",
                        "the Furnace command tree cannot register a command under the prefix of another plugin (the prefix of this command is '" + ns + "')");
            }
            bare = key.substring(colon + 1);
        }
        if (bare.isEmpty() || bare.indexOf(' ') >= 0 || bare.indexOf(':') >= 0) {
            throw new IllegalArgumentException("name that cannot be put on the command tree: '" + key + "'");
        }
        if (current != null) removeName(key);
        CompatCommands.Attached at = attached.get(command);
        java.util.Collection<String> added;
        if (at == null) {
            CompatCommands.Attached fresh = CompatCommands.attachName(command, bare);
            attached.put(command, fresh);
            if (hookedOwners.add(fresh.owner())) fresh.owner().own(() -> dropOwner(fresh.owner()));
            added = fresh.names();
        } else {
            added = CompatCommands.attachExtraName(at, bare);
        }
        for (String n : added) names.putIfAbsent(n, command);
        if (colon < 0 && !added.contains(bare) && names.get(bare) != command) {
            // Paper 는 그 키를 덮어쓴다. Furnace 트리는 바닐라·다른 플러그인 이름을 덮지 않는다(접두어 형태만)
            CompatCommands.ownerLogger(command).warning(CompatLang.t("compat.known-commands-put", key, bare, ns + ":" + bare));
        }
        return current;
    }

    /** 이름 하나를 트리에서 뺐다(knownCommands 에서 지웠다). */
    private synchronized void removeName(String name) {
        Command c = names.remove(name);
        if (c == null) return;
        CompatCommands.Attached at = attached.get(c);
        if (at == null) return;
        CompatCommands.detachName(at, name);
        if (!names.containsValue(c)) attached.remove(c);   // 마지막 이름이었다 — 이제 어디에도 안 올라 있다
    }

    /** knownCommands 의 바깥 모습: 읽기는 안쪽 저장소를, 지우기는 트리까지 반영한다. */
    private final class KnownView extends AbstractMap<String, Command> {
        @Override
        public Command get(Object key) {
            synchronized (SimpleCommandMap.this) {
                return names.get(key);
            }
        }

        @Override
        public boolean containsKey(Object key) {
            synchronized (SimpleCommandMap.this) {
                return names.containsKey(key);
            }
        }

        @Override
        public int size() {
            synchronized (SimpleCommandMap.this) {
                return names.size();
            }
        }

        /** 이름 하나를 그 명령으로 트리에 붙인다(Paper 의 knownCommands 도 넣으면 명령 트리에 붙는다 — helper 가 별칭을 이렇게 올린다). */
        @Override
        public Command put(String key, Command value) {
            if (key == null || value == null) throw new NullPointerException("knownCommands cannot hold null");
            return putName(key.toLowerCase(Locale.ROOT), value);
        }

        @Override
        public Command remove(Object key) {
            Command c;
            synchronized (SimpleCommandMap.this) {
                c = names.get(key);
                if (c == null) return null;
                removeName((String) key);
            }
            return c;
        }

        @Override
        public Set<Entry<String, Command>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public int size() { return KnownView.this.size(); }

                @Override
                public Iterator<Entry<String, Command>> iterator() {
                    List<Entry<String, Command>> snapshot;
                    synchronized (SimpleCommandMap.this) {
                        snapshot = new ArrayList<>(names.entrySet().size());
                        for (Map.Entry<String, Command> e : names.entrySet()) snapshot.add(new SimpleImmutableEntry<>(e));
                    }
                    Iterator<Entry<String, Command>> it = snapshot.iterator();
                    return new Iterator<>() {
                        private Entry<String, Command> last;

                        @Override
                        public boolean hasNext() { return it.hasNext(); }

                        @Override
                        public Entry<String, Command> next() {
                            last = it.next();
                            return last;
                        }

                        @Override
                        public void remove() {
                            if (last == null) throw new IllegalStateException();
                            KnownView.this.remove(last.getKey());
                            last = null;
                        }
                    };
                }

                @Override
                public void clear() {
                    for (String k : new ArrayList<>(KnownView.this.keySet())) KnownView.this.remove(k);
                }
            };
        }
    }
}
