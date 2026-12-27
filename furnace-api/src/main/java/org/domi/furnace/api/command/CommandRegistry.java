// 플러그인 명령 등록소. 등록하면 "이름"과 "플러그인이름:이름" 두 가지로 쓸 수 있고(Bukkit·Paper 와 같다),
// 접속자들의 명령 트리(자동완성)도 바로 갱신된다. 플러그인이 꺼지면 그 명령은 자동으로 빠진다.
package org.domi.furnace.api.command;

import java.util.Collection;
import java.util.List;
import org.domi.furnace.api.plugin.FurnacePlugin;

public interface CommandRegistry {

    /**
     * @param label   명령 이름(소문자, 공백·콜론 없음)
     * @param aliases 별칭(같은 규칙)
     * @return 실제로 등록된 이름들(바닐라·다른 플러그인 명령과 겹친 이름은 namespaced 형태만 등록된다)
     */
    Collection<String> register(FurnacePlugin plugin, String label, String description, List<String> aliases, BasicCommand command);

    default Collection<String> register(FurnacePlugin plugin, String label, BasicCommand command) {
        return register(plugin, label, "", List.of(), command);
    }

    /**
     * 명령 문자열을 실행 큐에 넣는다(앞의 '/' 는 있어도 없어도 된다). 어느 스레드에서 불러도 되며 전역 스레드로 넘어가 실행된다.
     * 돌려주는 값은 접수 여부(true)다. 명령 결과는 실행이 끝난 뒤 정해지므로 여기서 알 수 없다.
     */
    boolean dispatch(CommandSender sender, String commandLine);

    /**
     * 명령 트리의 루트에 그 이름의 명령이 있는가(바닐라·플러그인·"플러그인:이름" 모두, 대소문자 구분). 어느 스레드에서 불러도 된다.
     * 없는 이름을 {@link #dispatch} 하면 바닐라 오류 문장만 나온다. Bukkit.dispatchCommand 가 false 를 돌려줄지 가릴 때 쓴다.
     */
    boolean hasCommand(String name);

    void unregisterAll(FurnacePlugin plugin);

    /**
     * Brigadier 식 트리를 같은 명령 트리에 등록한다(BasicCommand 와 섞여 쓰이고, 이름 충돌 규칙도 같다).
     * 루트는 literal 이어야 한다. 별칭마다 같은 트리를 한 벌씩 더 붙인다.
     * @return 실제로 등록된 이름들
     */
    Collection<String> register(FurnacePlugin plugin, CommandBuilder root, String description, List<String> aliases);

    default Collection<String> register(FurnacePlugin plugin, CommandBuilder root) {
        return register(plugin, root, "", List.of());
    }

    /** 루트 아래 그 이름 노드의 주인. */
    enum RootKind { NONE, VANILLA, PLUGIN }

    /** 루트에 그 이름(대소문자 구분, "플러그인:이름" 포함)의 노드가 있으면 누구 것인가. 어느 스레드에서 불러도 된다. */
    RootKind rootKind(String name);

    /** 명령 트리 루트의 자식 이름 전부(바닐라·플러그인·"플러그인:이름", 트리 순서). 어느 스레드에서 불러도 된다. */
    Collection<String> rootNames();

    /**
     * Brigadier 의 루트 addChild 와 같은 등록(Paper Commands 등록기가 쓴다): 이름은 그대로 쓰고, 같은 이름 노드가 없으면 붙여 이 플러그인 것으로 하고,
     * 있으면 합친다(새 노드에 실행기가 있으면 바꾸고 자식은 같은 규칙으로 합침). 같은 CommandBuilder 객체는 늘 같은 서버 노드가 되므로
     * 리다이렉트로 이미 붙인 노드를 가리킬 수 있다. 접속자들의 명령 트리를 다시 보낸다.
     */
    void addRoot(FurnacePlugin plugin, CommandBuilder node);

    /** 루트에서 그 이름 노드를 뺀다(바닐라 명령이어도 — Brigadier removeCommand). 없으면 false. */
    boolean removeRoot(FurnacePlugin plugin, String name);

    /**
     * 바닐라 인자 형 하나를 reader 의 커서에서 읽는다(Paper ArgumentTypes 의 parse). 읽은 만큼 커서를 옮기고 {@link VanillaArg} 표의 값을 돌려준다.
     * 틀린 입력은 바닐라 문구의 {@link CommandParseException}. 어느 스레드에서 불러도 된다(DIMENSION 은 서버 월드 목록을 본다).
     */
    Object parseVanilla(CommandBuilder.ArgType.Vanilla type, CommandBuilder.ArgReader reader);

    /**
     * 바닐라 인자 형의 자동완성(input 의 start 부터). 선택자·좌표 따위는 출처를 본다(null 이면 출처 없이 — 바닐라에서 출처가 서버 출처가 아닐 때처럼).
     * 어느 스레드에서 불러도 된다.
     */
    java.util.concurrent.CompletableFuture<java.util.List<CommandBuilder.Suggestion>> suggestVanilla(CommandBuilder.ArgType.Vanilla type, CommandSourceView source,
                                                                                                    String input, int start);

    /** 바닐라 인자 형의 예시(바닐라 getExamples). */
    java.util.Collection<String> vanillaExamples(CommandBuilder.ArgType.Vanilla type);

    /** 이 플러그인이 등록한 명령 하나(이름 또는 "플러그인:이름")를 빼고 접속자들의 트리를 다시 보낸다. 없으면 false. */
    boolean unregister(FurnacePlugin plugin, String name);

    /**
     * key 그대로의 이름 하나만 트리에 붙인다("접두어:이름" 의 접두어가 이 플러그인이 아니어도 된다 — Bukkit knownCommands.put). 이미 있는 이름이면 빈 목록.
     * {@link #unregister} 로 뺀다.
     */
    default Collection<String> registerExact(FurnacePlugin plugin, String key, BasicCommand command) {
        throw new UnsupportedOperationException("registerExact");
    }

    /** 한 발신자의 명령 트리를 다시 보낸다(권한이 바뀐 뒤 등). 콘솔이면 아무 일도 없다. */
    void updateCommands(CommandSender sender);

    /** 접속자 모두의 명령 트리를 다시 보낸다. */
    void updateCommands();
}
