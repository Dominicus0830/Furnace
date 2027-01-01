package org.bukkit.craftbukkit.help;

import com.google.common.base.Preconditions;
import com.google.common.collect.Collections2;
import java.io.File;
import java.lang.invoke.MethodType;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.MultipleCommandAlias;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.command.VanillaCommandWrapper;
import org.bukkit.help.GenericCommandHelpTopic;
import org.bukkit.help.HelpMap;
import org.bukkit.help.HelpTopic;
import org.bukkit.help.HelpTopicComparator;
import org.bukkit.help.HelpTopicFactory;
import org.bukkit.help.IndexHelpTopic;
import org.domi.furnace.compat.nms.NmsShellCalls;

/**
 * Bukkit HelpMap(Paper 와 같은 이름 SimpleHelpMap — T-264). 플러그인이 넣은 항목·공장을 보관하고 돌려준다(이름은 대소문자 무시).
 * 명령마다 항목을 만드는 {@link #initializeCommands} 는 Paper 에서는 서버가 켤 때 부르지만, Furnace 의 /help 는 바닐라 명령 트리 도움말이라 플러그인이 부를 때만 만든다.
 * help.yml 읽기와 별칭 항목 클래스는 전체 껍데기에 있는 CraftBukkit 것을 쓴다.
 */
public class SimpleHelpMap implements HelpMap {

    private static final String PKG = "org.bukkit.craftbukkit.help.";

    private HelpTopic defaultTopic;
    private final Map<String, HelpTopic> helpTopics = new TreeMap<>(HelpTopicComparator.topicNameComparatorInstance());
    private final Map<Class<?>, HelpTopicFactory<?>> factories = new ConcurrentHashMap<>();
    private final CraftServer server;
    /** CraftBukkit HelpYamlReader(처음 쓸 때 만든다 — Paper 처럼 help.yml 이 없으면 만든다). */
    private Object yaml;

    /** Paper SimpleHelpMap(server). */
    public SimpleHelpMap(CraftServer server) {
        this.server = server;
        boolean commandsInIndex = helpYml().getBoolean("command-topics-in-master-index", true);
        this.defaultTopic = new IndexHelpTopic("Index", null, null,
                Collections2.filter(helpTopics.values(), t -> !isAliasTopic(t) && (commandsInIndex || t.getName().charAt(0) != '/')),
                "Use /help [n] to get page n of help.");
    }

    private static YamlConfiguration helpYml() {
        File f = new File("help.yml");
        return f.isFile() ? YamlConfiguration.loadConfiguration(f) : new YamlConfiguration();
    }

    private static boolean isAliasTopic(HelpTopic t) { return t.getClass().getName().equals(PKG + "CommandAliasHelpTopic"); }

    private static Class<?> shell(String name) {
        try {
            return Class.forName(PKG + name, true, SimpleHelpMap.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("SimpleHelpMap", name + " is only in the full compatibility shells");
        }
    }

    private Object readYaml(String method, Class<?> type) {
        Class<?> c = shell("HelpYamlReader");
        if (yaml == null) yaml = NmsShellCalls.construct(c, MethodType.methodType(void.class, org.bukkit.Server.class), server);
        return NmsShellCalls.invoke(c, method, MethodType.methodType(type), yaml);
    }

    @SuppressWarnings("unchecked")
    private List<HelpTopic> topics(String method) { return (List<HelpTopic>) readYaml(method, List.class); }

    @Override
    public synchronized HelpTopic getHelpTopic(String topicName) {
        return topicName.isEmpty() ? defaultTopic : helpTopics.get(topicName);
    }

    // Paper 처럼 살아 있는 보기를 준다(Skript 가 removeAll 로 자기 주제를 지운다)
    @Override
    public synchronized Collection<HelpTopic> getHelpTopics() { return helpTopics.values(); }

    @Override
    public synchronized void addTopic(HelpTopic topic) {
        helpTopics.putIfAbsent(topic.getName(), topic);   // CraftBukkit: 이미 있는 이름은 덮지 않는다
    }

    @Override
    public synchronized void clear() { helpTopics.clear(); }

    /** CraftBukkit: help.yml 을 (다시) 읽어 운영자가 적은 항목과 목차를 넣는다. "Default" 목차는 빈 이름의 항목이 된다. */
    public synchronized void initializeGeneralTopics() {
        yaml = null;
        topics("getGeneralTopics").forEach(this::addTopic);
        for (HelpTopic t : topics("getIndexTopics")) {
            if (t.getName().equals("Default")) defaultTopic = t;
            else addTopic(t);
        }
    }

    /** CraftBukkit: 등록된 명령마다 항목을, 별칭·플러그인마다 목차를 만들고 help.yml 의 고칠 내용을 입힌다. */
    public synchronized void initializeCommands() {
        Set<String> ignored = new HashSet<>(getIgnoredPlugins());
        if (ignored.contains("All")) return;   // 자동 항목을 모두 끈다
        Collection<Command> commands = server.getCommandMap().getCommands();

        for (Command command : commands) {
            if (commandInIgnoredPlugin(command, ignored)) continue;
            HelpTopicFactory<?> factory = factoryOf(command);
            HelpTopic topic = factory == null ? commandTopic(command) : create(factory, command);
            if (topic != null) addTopic(topic);
        }

        Class<?> aliasTopic = shell("CommandAliasHelpTopic");
        for (Command command : commands) {
            if (commandInIgnoredPlugin(command, ignored)) continue;
            for (String alias : command.getAliases()) {
                if (server.getCommandMap().getCommand(alias) != command) continue;   // 다른 명령이 가져간 별칭
                addTopic((HelpTopic) NmsShellCalls.construct(aliasTopic,
                        MethodType.methodType(void.class, String.class, String.class, HelpMap.class), "/" + alias, "/" + command.getLabel(), this));
            }
        }
        Collection<HelpTopic> aliases = Collections2.filter(helpTopics.values(), SimpleHelpMap::isAliasTopic);
        if (!aliases.isEmpty()) addTopic(new IndexHelpTopic("Aliases", "Lists command aliases", null, aliases));

        Map<String, Set<HelpTopic>> indexes = new HashMap<>();
        fillPluginIndexes(indexes, commands);
        indexes.forEach((plugin, topics) -> addTopic(new IndexHelpTopic(plugin, "All commands for " + plugin, null, topics,
                "Below is a list of all " + plugin + " commands:")));

        for (Object amendment : (List<?>) readYaml("getTopicAmendments", List.class)) {
            HelpTopic topic = helpTopics.get(amended(amendment, "getTopicName"));
            if (topic == null) continue;
            topic.amendTopic(amended(amendment, "getShortText"), amended(amendment, "getFullText"));
            String permission = amended(amendment, "getPermission");
            if (permission != null) topic.amendCanSee(permission);
        }
    }

    private static String amended(Object amendment, String getter) {
        return (String) NmsShellCalls.invoke(amendment.getClass(), getter, MethodType.methodType(String.class), amendment);
    }

    /** 공장이 없는 명령의 항목. CraftBukkit 은 여러 명령을 부르는 별칭의 공장을 처음부터 넣어 둔다. */
    private static HelpTopic commandTopic(Command command) {
        if (!(command instanceof MultipleCommandAlias)) return new GenericCommandHelpTopic(command);
        return (HelpTopic) NmsShellCalls.construct(shell("MultipleCommandAliasHelpTopic"), MethodType.methodType(void.class, MultipleCommandAlias.class), command);
    }

    private HelpTopicFactory<?> factoryOf(Command command) {
        for (var e : factories.entrySet()) {
            if (e.getKey().isInstance(command) || command instanceof PluginCommand p && e.getKey().isInstance(p.getExecutor())) return e.getValue();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static HelpTopic create(HelpTopicFactory<?> factory, Command command) { return ((HelpTopicFactory<Command>) factory).createTopic(command); }

    private void fillPluginIndexes(Map<String, Set<HelpTopic>> pluginIndexes, Collection<? extends Command> commands) {
        for (Command command : commands) {
            String plugin = getCommandPluginName(command);
            HelpTopic topic = plugin == null ? null : getHelpTopic("/" + command.getLabel());
            if (topic != null) pluginIndexes.computeIfAbsent(plugin, k -> new TreeSet<>(HelpTopicComparator.helpTopicComparatorInstance())).add(topic);
        }
    }

    private String getCommandPluginName(Command command) {
        if (command instanceof VanillaCommandWrapper) return "Minecraft";
        if (command instanceof BukkitCommand) return "Bukkit";
        return command instanceof PluginIdentifiableCommand p ? p.getPlugin().getName() : null;
    }

    private boolean commandInIgnoredPlugin(Command command, Set<String> ignoredPlugins) {
        if (command instanceof BukkitCommand && ignoredPlugins.contains("Bukkit")) return true;
        return command instanceof PluginIdentifiableCommand p && ignoredPlugins.contains(p.getPlugin().getName());
    }

    @Override
    public void registerHelpTopicFactory(Class<?> commandClass, HelpTopicFactory<?> factory) {
        Preconditions.checkArgument(Command.class.isAssignableFrom(commandClass) || CommandExecutor.class.isAssignableFrom(commandClass),
                "commandClass (%s) must implement either Command or CommandExecutor", commandClass.getName());
        factories.put(commandClass, factory);
    }

    /** 시험·진단용: 등록된 공장. */
    public HelpTopicFactory<?> factoryFor(Class<?> commandClass) { return factories.get(commandClass); }

    @Override
    public List<String> getIgnoredPlugins() { return helpYml().getStringList("ignore-plugins"); }
}
