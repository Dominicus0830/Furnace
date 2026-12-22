+++
title = "점수판·보스바·지도"
description = "팀과 목표 점수, 플레이어별 점수판, 사이드바, 저장되는 보스바, 지도 만들기와 그림 그리기."
+++

화면 연출 가운데 서버에 상태가 남는 것들입니다. 채팅·제목·소리처럼 한 번 보내고 끝나는 연출은 [글자와 화면](api:text)에서 설명합니다.

| 하고 싶은 것 | 사용할 것 |
|---|---|
| 글 줄만 보여 주는 사이드바 | `Sidebar`(가장 간단합니다) |
| 팀, 이름표 색, 점수 기록 | `server().scoreboards()` |
| 플러그인이 관리하는 보스바 | `BossBar` |
| `/bossbar` 처럼 저장되는 보스바 | `server().serverBossBars()` |
| 지도에 그림 그리기 | `server().maps()` |

## 점수판

`server().scoreboards().main()` 은 `/team`·`/scoreboard` 명령이 다루는 주 점수판입니다. 월드와 함께 저장됩니다. `create()` 는 저장되지 않는 새 점수판을 만들며, `show(player, board)` 로 보여 준 사람에게만 보입니다. 모든 메서드는 어느 스레드에서나 호출할 수 있고, 바꾸면 보고 있는 화면에 바로 반영됩니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.scoreboard.DisplaySlot;
import org.domi.furnace.api.scoreboard.Objective;
import org.domi.furnace.api.scoreboard.Scoreboard;
import org.domi.furnace.api.scoreboard.Team;
import org.domi.furnace.api.scoreboard.TeamOption;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;

public final class Match extends FurnacePlugin {

    void start(Player red, Player blue) {
        Scoreboard board = server().scoreboards().create();

        Team redTeam = board.createTeam("red");
        redTeam.color(NamedTextColor.RED);
        redTeam.prefix(Text.text("[빨강] ", NamedTextColor.RED));
        redTeam.friendlyFire(false);
        redTeam.nameTagVisibility(TeamOption.OTHER_TEAMS);
        redTeam.addEntry(red.name());

        Objective kills = board.createObjective("kills", "dummy", Text.text("처치"));
        board.display(DisplaySlot.SIDEBAR, kills);
        kills.setScore(red.name(), 0);
        kills.addScore(red.name(), 1);

        server().scoreboards().show(red, board);
        server().scoreboards().show(blue, board);
    }

    void end(Player player) {
        // 주 점수판을 다시 보여 주면 되돌아간다
        server().scoreboards().show(player, server().scoreboards().main());
    }
}
```

- 팀은 `color`·`prefix`·`suffix`·`friendlyFire`·`seeFriendlyInvisibles`·`collisionRule`·`nameTagVisibility`·`deathMessageVisibility` 를 가집니다. 팀 색은 기본 16색만 됩니다.
- 목표의 기준(`criteria`)은 `dummy`·`deathCount`·`playerKillCount`·`health` 등 바닐라 이름을 씁니다. `health` 처럼 읽기 전용인 기준에 점수를 쓰면 오류가 납니다.
- 표시 위치는 `DisplaySlot.LIST`(탭 목록)·`SIDEBAR`·`BELOW_NAME`(이름표 아래)입니다. 팀 색별 사이드바는 `display("sidebar.team.red", objective)` 로 지정합니다.
- `NumberFormat` 으로 점수 숫자를 숨기거나 꾸밀 수 있습니다.

## 사이드바

`Sidebar` 는 점수 숫자 없이 글 줄만 보여 주는 화면입니다. 제목과 최대 15줄이며, 바뀐 줄만 전송됩니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.scoreboard.Sidebar;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;

public final class InfoBoard {

    private final Sidebar sidebar = Sidebar.of(Text.text("안내", NamedTextColor.GOLD));

    void show(Player player) {
        sidebar.lines(Text.text("접속자 3"), Text.text("라운드 1"));
        player.showSidebar(sidebar);
    }

    void update(int round) {
        sidebar.line(1, Text.text("라운드 " + round));
    }
}
```

## 저장되는 보스바

`BossBar` 객체는 플러그인이 `player.showBossBar(bar)` 로 직접 관리합니다(이름·진행도를 바꾸면 보는 사람 화면에 반영됩니다). `server().serverBossBars()` 는 `/bossbar` 명령의 보스바처럼 **키를 가지고 월드에 저장되는** 보스바입니다.

```java
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.bossbar.ServerBossBars;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class EventBar extends FurnacePlugin {

    void open(Player player) {
        ServerBossBars.Entry bar = server().serverBossBars().get("myplugin:event");
        if (bar == null) bar = server().serverBossBars().create("myplugin:event", Text.text("월드 이벤트"));
        bar.color(BossBar.Color.PURPLE);
        bar.overlay(BossBar.Overlay.NOTCHED_10);
        bar.max(1000);
        bar.value(250);
        bar.addPlayer(player);
    }
}
```

## 지도

`server().maps()` 는 지도를 새로 만들거나 있는 지도를 가져옵니다. 칸에 직접 색을 칠하거나(`setPixel`, 저장됨), 사람마다 다른 그림을 그리는 그리기 도구(`setRenderer`)를 붙일 수 있습니다.

```java
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.map.MapCanvas;
import org.domi.furnace.api.map.MapFrame;
import org.domi.furnace.api.plugin.FurnacePlugin;

public final class Poster extends FurnacePlugin {

    void give(Player player) {
        MapCanvas map = server().maps().create("minecraft:overworld", 0, 0, 0);
        byte red = MapFrame.color(4, 2);            // 바닐라 지도 기본색 번호와 밝기
        for (int x = 0; x < 128; x++) {
            for (int y = 0; y < 16; y++) map.setPixel(x, y, red);
        }
        player.inventory().set(0, map.item());
    }
}
```

`MapMarker` 로 지도 위에 표시를 올릴 수 있고, `map.send(viewer, frame)` 은 저장된 지도를 바꾸지 않고 한 사람에게만 그림 한 장을 보냅니다. 지도 아이템을 새로 만들 때는 `world.createExplorerMapNow(...)` 로 바닐라 탐험 지도를 만들 수도 있습니다.

## 관련 레퍼런스

- [점수판](ref:scoreboard) — `Scoreboards`·`Scoreboard`·`Team`·`Objective`·`Sidebar`
- [보스바](ref:bossbar) — `BossBar`·`ServerBossBars`
- [지도](ref:map) — `Maps`·`MapCanvas`·`MapFrame`
