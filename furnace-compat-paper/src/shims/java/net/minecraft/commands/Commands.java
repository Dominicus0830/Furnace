package net.minecraft.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;

/**
 * 바닐라 명령 관리자(Mojang 이름 shim) — {@code MinecraftServer#getCommands()}. 디스패처는 서버 명령 트리를 비추는 거울이다
 * ({@link org.domi.furnace.compat.nms.NmsCommands}): 플러그인이 {@code getDispatcher().register(…)} 로 붙인 명령은 그 플러그인 명령으로 서버 트리에 올라가
 * 접속자에게 보내지고 실행·자동완성되며, 서버의 다른 명령은 루트마다 그림자 노드로 보인다. 실행 메서드는 줄 그대로 서버가 돌린다(같은 큐·같은 이벤트·같은 오류 문구).
 * 바닐라 생성자(2026-12-23)는 바닐라 명령을 새 디스패처에 다시 등록한다. 그 디스패처는 Paper 처럼 서버 트리에 이어지지 않는다. 트리 모양과 조건은 Paper 몸통이고,
 * 서버에 같은 이름의 명령이 있으면 실행은 서버가 그 줄을 돌린다(결과가 서버 명령과 같게).
 */
class Commands {

    /** 바닐라 필드: 이 관리자의 디스패처(서버 트리 거울). */
    private final CommandDispatcher<CommandSourceStack> dispatcher;

    /** Paper 필드: 바닐라 명령의 뿌리 노드(플러그인 명령은 없다). */
    public final java.util.List<com.mojang.brigadier.tree.CommandNode<CommandSourceStack>> vanillaCommandNodes = new java.util.ArrayList<>();

    private Commands(CommandDispatcher<CommandSourceStack> dispatcher) { this.dispatcher = dispatcher; }

    /** CraftBukkit 생성자: 빈 디스패처. */
    public Commands() { this(new CommandDispatcher<>()); }

    /** 바닐라 CommandSelection: 어느 서버의 명령까지 등록하나. */
    public static enum CommandSelection {
        ALL(true, true), DEDICATED(false, true), INTEGRATED(true, false);

        final boolean includeIntegrated;
        final boolean includeDedicated;

        private CommandSelection(boolean includeIntegrated, boolean includeDedicated) {
            this.includeIntegrated = includeIntegrated;
            this.includeDedicated = includeDedicated;
        }
    }

    /** Paper 생성자: 바닐라 명령을 새 디스패처에 등록한다(IDE 전용 명령은 서버처럼 빠진다). */
    public Commands(CommandSelection environment, CommandBuildContext commandRegistryAccess) {
        this.dispatcher = org.domi.furnace.compat.nms.NmsCommandRegistry.build(environment != CommandSelection.INTEGRATED,
                environment.includeDedicated, environment.includeIntegrated, commandRegistryAccess);
        this.vanillaCommandNodes.addAll(this.dispatcher.getRoot().getChildren());
    }

    /**
     * 바닐라 validate: 지금 서버 레지스트리로 바닐라 명령을 한 번 등록해 본다(등록이 안 되면 던진다). Paper 의 인자 형 등록 검사는 바닐라 명령만 담은 트리에는
     * 걸릴 것이 없고, 호환 계층은 인자 형 표를 채우지 않아 하지 않는다. 모호한 인자 경고 로그도 내지 않는다.
     */
    public static void validate() {
        new Commands(CommandSelection.ALL, org.domi.furnace.compat.nms.NmsCommandRegistry.validationContext());
    }

    /** 호환 모듈 전용 — 그 디스패처를 든 관리자. */
    public static Commands furnaceOf(CommandDispatcher<CommandSourceStack> dispatcher) { return new Commands(java.util.Objects.requireNonNull(dispatcher, "dispatcher")); }

    /** 바닐라 getDispatcher: 서버 명령 트리를 비추는 디스패처. */
    public CommandDispatcher<CommandSourceStack> getDispatcher() { return dispatcher; }

    /** 바닐라 performPrefixedCommand: 앞 '/' 를 떼고 서버 명령 큐로 실행한다(실패는 출처에 빨간 문구). */
    public int performPrefixedCommand(CommandSourceStack source, String command) { return performPrefixedCommand(source, command, command); }

    /** Paper performPrefixedCommand(label): label 은 타이밍 이름일 뿐 — 실행은 같다. */
    public int performPrefixedCommand(CommandSourceStack source, String command, String label) {
        return org.domi.furnace.compat.command.BrigadierCommands.performLine(command.startsWith("/") ? command.substring(1) : command, source);
    }

    /**
     * Paper dispatchServerCommand(콘솔 입력 길): 앞 '/' 를 떼고 {@code ServerCommandEvent} 를 부른 뒤, 취소되지 않았으면 처리기가 고친 줄을
     * 빈 칸으로 나눠 다시 이은 것을 실행한다.
     */
    public int dispatchServerCommand(CommandSourceStack source, String command) {
        if (command.startsWith("/")) command = command.substring(1);
        org.bukkit.event.server.ServerCommandEvent event = new org.bukkit.event.server.ServerCommandEvent(source.getBukkitSender(), command);
        org.bukkit.Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) return 0;
        String[] parts = event.getCommand().split(" ");
        if (parts.length == 0) return 0;
        String line = String.join(" ", parts);
        return performPrefixedCommand(source, line, line);
    }

    /** 바닐라 performCommand: 읽은 결과의 줄을 그 출처로 실행한다(서버가 다시 읽는다 — 읽기 실패면 같은 오류 문구). */
    public int performCommand(ParseResults<CommandSourceStack> parse, String command) { return performCommand(parse, command, command); }

    /** Paper performCommand(label): Furnace 는 명령 예외를 서버가 잡아 바닐라처럼 알린다. */
    public int performCommand(ParseResults<CommandSourceStack> parse, String command, String label) {
        CommandSourceStack source = parse.getContext().getSource();
        String line = parse.getReader().getString().substring(parse.getContext().getRange().getStart());
        return org.domi.furnace.compat.command.BrigadierCommands.performLine(line, source);
    }

    /** Paper 비공개 sendAsync: 서버의 명령 트리 보내기(같은 이벤트)를 탄다 — 거울의 그림자 노드는 뿌리만 있어 여기서 트리를 짓지 않는다. */
    private void sendAsync(net.minecraft.server.level.ServerPlayer player) { sendCommands(player); }

    /**
     * Paper 비공개 runSync: 같은 길(서버가 {@code PlayerCommandSendEvent} 를 부르고 보낸다). Brigadier 트리를 패킷으로 바꾸는 길이 없어
     * 넘겨받은 {@code root} 대신 서버의 트리가 간다.
     */
    private void runSync(net.minecraft.server.level.ServerPlayer player, java.util.Collection<String> bukkit,
                         com.mojang.brigadier.tree.RootCommandNode<CommandSourceStack> root) {
        sendCommands(player);
    }

    /** 바닐라 sendCommands: 그 플레이어에게 쓸 수 있는 명령 트리를 다시 보낸다(Paper 의 비동기 이벤트·트리 거르기는 서버가 한다). */
    public void sendCommands(net.minecraft.server.level.ServerPlayer player) {
        org.domi.furnace.compat.paper.Compat.furnace().commands().updateCommands(org.domi.furnace.compat.paper.Compat.furnaceSender(player.getBukkitEntity()));
    }
}
