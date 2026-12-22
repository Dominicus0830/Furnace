+++
title = "명령"
description = "단순 명령과 트리 명령, 인자와 자동완성, 권한, 실행 중 등록·해제."
+++

명령은 `server().commands()` 로 등록합니다. 등록 방식은 두 가지이며, 둘 다 같은 명령 트리에 등록되고 앞으로도 계속 지원됩니다.

- **단순 명령**: 인자를 문자열 배열로 받습니다.
- **트리 명령**: 인자 종류와 자동완성을 노드로 구성합니다.

## 단순 명령

```java
import java.util.List;
import org.domi.furnace.api.command.BasicCommand;
import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class EchoPlugin extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().commands().register(this, "echo", "받은 글을 그대로 돌려줍니다", List.of("say2"), new BasicCommand() {
            @Override
            public void execute(CommandSender sender, String[] args) {
                sender.sendMessage(Text.text(String.join(" ", args)));
            }

            @Override
            public List<String> suggest(CommandSender sender, String[] args) {
                return args.length == 1 ? List.of("hello", "world") : List.of();
            }

            @Override
            public String permission() {
                return "echo.use";
            }
        });
    }
}
```

- 명령은 전역 스레드에서 실행됩니다. 월드나 엔티티를 다루려면 스케줄러로 작업을 넘겨야 합니다([스레드와 스케줄러](api:threading)).
- 명령은 `echo` 와 `플러그인이름:echo` 두 가지 이름으로 실행할 수 있습니다. 바닐라나 다른 플러그인의 명령과 이름이 겹치면 `플러그인이름:echo` 로만 등록됩니다.
- `permission()` 이나 `canUse(sender)` 가 `false` 인 사용자에게는 자동 완성에 표시되지 않고, 실행도 거부됩니다.

## 트리 명령

인자 종류를 지정하면 클라이언트가 입력값을 검사하고 색으로 구분해 표시합니다.

```java
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandBuilder.ArgType;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

import java.util.List;

public final class WarpPlugin extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().commands().register(this,
                CommandBuilder.literal("warp")
                        .requiresPermission("warps.use")
                        .then(CommandBuilder.literal("list").executes(ctx -> {
                            ctx.sender().sendMessage(Text.text("spawn, mine, farm"));
                            return 1;
                        }))
                        .then(CommandBuilder.argument("name", ArgType.word())
                                .suggests((sender, partial) -> List.of("spawn", "mine", "farm"))
                                .executes(ctx -> {
                                    if (ctx.sender() instanceof Player p) {
                                        p.sendMessage(Text.text(ctx.getString("name") + " 로 이동합니다"));
                                    }
                                    return 1;
                                })
                                .then(CommandBuilder.argument("delay", ArgType.integer(0, 60))
                                        .executes(ctx -> {
                                            int seconds = ctx.getInt("delay");
                                            ctx.sender().sendMessage(Text.text(seconds + "초 뒤 이동합니다"));
                                            return 1;
                                        }))));
    }
}
```

| 인자 종류 | 입력할 수 있는 값 |
|---|---|
| `ArgType.bool()` | `true`·`false` |
| `ArgType.integer()`·`integer(min, max)` | 정수(범위 제한 가능) |
| `ArgType.decimal()`·`decimal(min, max)` | 실수 |
| `ArgType.word()` | 공백 없는 한 단어 |
| `ArgType.string()` | 따옴표로 묶을 수 있는 문장 |
| `ArgType.greedy()` | 줄 끝까지 남은 글 전체 |

`requires(sender -> …)` 로 노드마다 실행 조건을 지정할 수 있습니다. 조건을 만족하지 않는 사용자에게는 해당 노드가 자동 완성에 표시되지 않습니다.

## 바닐라 인자

`/tp` 의 대상 선택자나 좌표처럼 바닐라 명령이 쓰는 인자를 그대로 사용할 수 있습니다. 클라이언트의 자동 완성과 오류 표시도 바닐라와 같습니다. 읽은 값은 `ctx.arguments().get(이름).value()` 로 꺼내며, 형식은 인자 종류마다 정해져 있습니다.

```java
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandBuilder.ArgType;
import org.domi.furnace.api.command.VanillaArg;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.BlockPos;

public final class MarkCommand extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().commands().register(this,
                CommandBuilder.literal("mark")
                        .requiresPermission("mark.use")
                        .then(CommandBuilder.argument("targets", ArgType.vanilla(VanillaArg.ENTITIES))
                                .executes(ctx -> {
                                    var selector = (VanillaArg.Selector) ctx.arguments().get("targets").value();
                                    var targets = selector.resolve(ctx.source());     // @a, @e[type=…] 를 지금 푼다
                                    for (Entity e : targets) {
                                        e.editState(s -> {
                                            s.setGlowingTag(true);
                                            return null;
                                        });
                                    }
                                    return targets.size();
                                }))
                        .then(CommandBuilder.literal("at")
                                .then(CommandBuilder.argument("pos", ArgType.vanilla(VanillaArg.BLOCK_POS))
                                        .executes(ctx -> {
                                            var coords = (VanillaArg.BlockCoordinates) ctx.arguments().get("pos").value();
                                            BlockPos pos = coords.resolve(ctx.source());   // ~ ~1 ~ 지원
                                            logger().info(pos.toString());
                                            return 1;
                                        }))));
    }
}
```

| 인자 | 읽은 값 |
|---|---|
| `ENTITY`·`ENTITIES`·`PLAYER`·`PLAYERS` | `VanillaArg.Selector`(`resolve(source)`) |
| `BLOCK_POS`·`VEC3`·`VEC2` | `BlockCoordinates`·`Coordinates`(`~`·`^` 지원) |
| `GAME_PROFILE` | `VanillaArg.Profiles` |
| `BLOCK_STATE`·`ITEM_STACK`·`ITEM_PREDICATE` | `BlockInput`·`ItemStack`·`Predicate<ItemStack>` |
| `COMPONENT`·`STYLE`·`MESSAGE` | `Text`·`Style`·`VanillaArg.Message` |
| `INT_RANGE`·`FLOAT_RANGE`·`TIME` | `VanillaArg.Range`·틱 수 |
| `DIMENSION`·`GAME_MODE`·`UUID` | `World`·`GameMode`·`UUID` |
| `COLOR`·`RESOURCE_LOCATION`·`SCOREBOARD_SLOT` 등 | 문자열 |

`BLOCK_PREDICATE` 는 입력을 읽고 클라이언트에 표시하는 것까지만 지원합니다.

`ctx.source()` 는 명령이 실행되는 자리입니다. `/execute as … at …` 로 실행하면 그 위치·시선·월드·실행 엔티티가 여기에 담기고, `sender()` 는 처음 명령을 보낸 사람 그대로입니다.

## 직접 만드는 인자와 자동완성

`ArgType.custom(클라이언트 표시 형, 읽개)` 로 원하는 형식을 직접 읽을 수 있습니다. 잘못된 입력에는 `CommandParseException` 을 던지면 바닐라와 같은 빨간 오류가 표시됩니다. 앞에서 읽은 인자에 따라 후보가 달라져야 하면 `suggests(ContextSuggester)` 를 사용합니다.

```java
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.command.CommandBuilder.ArgType;
import org.domi.furnace.api.command.CommandParseException;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class TimedCommand extends FurnacePlugin {

    @Override
    public void onEnable() {
        ArgType duration = ArgType.custom(ArgType.word(), reader -> {
            String input = reader.input();
            int start = reader.cursor();
            int end = input.indexOf(' ', start) < 0 ? input.length() : input.indexOf(' ', start);
            String token = input.substring(start, end);
            try {
                reader.cursor(end);                                    // 읽은 만큼 커서를 옮긴다
                return Duration.ofSeconds(Long.parseLong(token.replace("s", "")));
            } catch (NumberFormatException e) {
                throw new CommandParseException(Text.text("시간은 30s 처럼 적습니다"), input, start);
            }
        });

        server().commands().register(this,
                CommandBuilder.literal("mute")
                        .then(CommandBuilder.argument("time", duration)
                                .suggests((ctx, input, start) -> CompletableFuture.completedFuture(List.of(
                                        new CommandBuilder.Suggestion(start, input.length(), "30s",
                                                Text.text("30초"), false))))
                                .executes(ctx -> {
                                    var time = (Duration) ctx.arguments().get("time").value();
                                    ctx.sender().sendMessage(Text.text(time.toSeconds() + "초"));
                                    return 1;
                                })));
    }
}
```

## 리다이렉트와 포크

Brigadier 처럼 다른 명령으로 이어 붙일 수 있습니다. `redirect(target)` 은 이 노드 다음 입력을 `target` 의 자식으로 읽고, `fork(target, modifier)` 는 `/execute as @a` 처럼 출처마다 갈라 실행합니다. 이미 있는 명령은 `CommandBuilder.serverCommand("teleport")`, 루트는 `CommandBuilder.serverRoot()` 로 가리킵니다.

```java
import org.domi.furnace.api.command.CommandBuilder;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class TpAlias extends FurnacePlugin {

    @Override
    public void onEnable() {
        server().commands().register(this,
                CommandBuilder.literal("go").redirect(CommandBuilder.serverCommand("teleport")));
    }
}
```

## 실행 중 등록과 해제

- `register` 를 호출하면 접속 중인 모든 플레이어에게 명령 목록을 즉시 다시 전송합니다.
- `unregister(plugin, 이름)` 은 명령 하나를 해제합니다. 플러그인이 비활성화되면 그 플러그인의 명령이 모두 해제됩니다.
- 권한이 변경된 뒤에는 `updateCommands(sender)` 로 해당 사용자의 명령 목록만 다시 전송할 수 있습니다.

## 명령 목록 확인

`hasCommand(name)`·`rootNames()`·`rootKind(name)` 으로 지금 명령 트리에 무엇이 있는지, 바닐라 명령인지 플러그인 명령인지 확인할 수 있습니다. 원격 콘솔(RCON)로 들어온 발신자는 `RemoteConsoleSender` 입니다.

## 다른 명령 실행

`server().dispatchCommand(sender, "give Steve diamond")` 는 명령을 실행 대기열에 추가합니다. 어느 스레드에서 호출해도 되며, 명령은 전역 스레드에서 실행됩니다. 콘솔 권한으로 실행하려면 `server().console()` 을 발신자로 전달하세요.

## 자동완성 가로채기

`AsyncTabCompleteEvent` 는 플레이어가 Tab 을 눌렀을 때, 서버가 명령 트리를 조회하기 전에 호출됩니다. 후보를 직접 채우면 서버는 명령 트리에서 후보를 만들지 않습니다. 비동기 이벤트이므로 DB 에서 후보를 조회해도 됩니다.

## 권한

권한 노드는 설명 파일의 `permissions:` 에 적거나 `server().permissions().register(...)` 로 등록합니다. 기본값은 `TRUE`·`FALSE`·`OP`·`NOT_OP` 중에서 지정하며, 하위 노드를 둘 수 있습니다.

플레이어에게 직접 권한을 주려면 `player.addAttachment(plugin)` 으로 권한 첨부를 만들고 `setPermission(node, value)` 를 호출합니다. 권한 첨부는 플러그인이 비활성화되면 함께 삭제됩니다.

클라이언트에 보내는 명령 트리의 노드는 `ClientCommandNode` 이며, `AsyncPlayerSendCommandsEvent` 에서 그 플레이어 몫의 복사본을 고칠 수 있습니다. 실행 위치를 뜻하는 `ctx.source()` 의 타입은 `CommandSourceView` 입니다.

## 관련 레퍼런스

- [명령](ref:command) — `CommandRegistry`·`BasicCommand`·`CommandBuilder`·`CommandSender`
- [권한](ref:permission) — `Permission`·`PermissionManager`·`Permissible`·`PermissionAttachment`
