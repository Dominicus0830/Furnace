+++
title = "글자와 화면"
description = "Text 와 마크업, 템플릿, 직렬화, 번역, 액션바·제목·소리·입자·보스바·사이드바·탭 목록."
+++

채팅·이름표·아이템 이름·메뉴 제목처럼 화면에 표시되는 글은 모두 `Text` 로 표현합니다. `Text` 는 한 번 만들면 바뀌지 않는 불변 값이며, 바닐라 1.21.1 의 JSON·NBT 와 바이트 단위까지 같은 형식으로 변환됩니다. 외부 라이브러리 없이 `furnace-api` 안에 포함되어 있습니다.

## Text 만들기

```java
import org.domi.furnace.api.text.ClickEvent;
import org.domi.furnace.api.text.HoverEvent;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextDecoration;

public final class Messages {

    static Text rulesLink() {
        return Text.text("[규칙 보기]", NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.runCommand("/rules"))
                .hoverEvent(HoverEvent.showText(Text.text("눌러서 규칙을 엽니다")));
    }

    static Text welcome(String name) {
        return Text.join(
                Text.text("어서 오세요, ", NamedTextColor.GRAY),
                Text.text(name, NamedTextColor.GOLD),
                Text.text("님! "),
                rulesLink());
    }

    static Text vanillaKey() {
        // 클라이언트 언어에 맞게 번역되는 바닐라 문구
        return Text.translatable("block.minecraft.diamond_block");
    }
}
```

`Text` 에서 자주 쓰는 메서드는 다음과 같습니다.

- 구성과 서식: `append`·`color`·`decorate`·`clickEvent`·`hoverEvent`·`insertion`·`font`
- `replaceText(...)`: 글자를 찾아 다른 내용으로 바꿉니다.
- `compact()`: 같은 서식이 이어지는 부분을 합쳐 구조를 단순하게 만듭니다.
- `plainText()`: 색과 서식을 제외한 글자만 꺼냅니다.

## 마크업

MiniMessage 문법을 그대로 해석합니다. 설정 파일에서 메시지를 읽어 올 때 편리합니다.

```java
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.markup.Placeholder;
import org.domi.furnace.api.text.markup.TextMarkup;
import org.domi.furnace.api.text.markup.TextTemplate;

public final class Markup {

    static final TextMarkup MM = TextMarkup.markup();

    static Text joined(String player) {
        // unparsed: 플레이어 이름에 들어 있는 < > 를 태그로 해석하지 않는다
        return MM.deserialize("<gradient:#ff5f6d:#ffc371><bold><name></bold> 님이 들어왔습니다", Placeholder.unparsed("name", player));
    }

    // 자주 쓰는 메시지는 한 번만 해석해 두고, 이후에는 자리표시자만 채워서 사용한다
    static final TextTemplate KILL = TextTemplate.compile("<red><killer></red> → <gray><victim>", "killer", "victim");

    static Text kill(String killer, String victim) {
        return KILL.fill("killer", killer, "victim", victim);
    }
}
```

- 지원하는 태그는 색, 꾸밈 외에 `<click>`·`<hover>`·`<key>`·`<lang>`·`<insert>`·`<font>`·`<newline>`·`<selector>`·`<score>`·`<nbt>`·`<gradient>`·`<rainbow>`·`<transition>`·`<pride>`·`<pre>`·`<reset>` 입니다.
- `serialize(text)` 는 `Text` 를 마크업 문자열로 되돌립니다.
- `escapeTags(s)` 는 입력에 들어 있는 태그가 해석되지 않고 글자 그대로 표시되게 합니다.
- `stripTags(s)` 는 태그를 제거하고 글자만 남깁니다.
- 알 수 없는 태그는 글자 그대로 남습니다. 인자가 잘못된 태그는 오류 위치와 함께 `MarkupParseException` 을 던집니다.
- `TextMarkup.builder().strict(true)` 를 사용하면 알 수 없는 태그도 오류로 처리하는 엄격한 모드로 해석할 수 있습니다.

## 잇기, 바꾸기, 살펴보기

여러 조각을 구분자로 잇거나, 완성된 글에서 특정 부분만 바꿀 때 사용합니다.

```java
import java.util.List;
import org.domi.furnace.api.text.JoinConfiguration;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.TextReplacement;

public final class Formatting {

    static Text names(List<Text> players) {
        // "a, b 그리고 c"
        return Text.join(JoinConfiguration.builder()
                .separator(Text.text(", "))
                .lastSeparator(Text.text(" 그리고 "))
                .build(), players);
    }

    static Text highlight(Text message, String keyword) {
        return message.replaceText(TextReplacement.literal(keyword, Text.text(keyword, NamedTextColor.YELLOW)));
    }

    static Text linkFirstUrl(Text message) {
        return message.replaceText(b -> b
                .match("https?://\\S+")
                .replacement(m -> Text.text(m.group(), NamedTextColor.AQUA))
                .once());
    }
}
```

`TextColor.color(0x66CCFF)`·`TextColor.fromHexString("#66CCFF")` 로 원하는 색을 만들고, `TextColor.lerp(t, a, b)` 로 두 색 사이를 계산합니다. 서식 묶음만 따로 다루려면 `Style` 을 사용합니다. 같은 서식을 여러 글에 `mergeStyle` 로 얹을 수 있습니다.

## 내 태그와 숫자·날짜 서식

마크업에 플러그인 전용 태그를 더할 수 있습니다. `Formatter` 는 숫자·날짜·개수에 따른 문구를 태그로 만들어 줍니다.

```java
import java.time.LocalDate;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Style;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.markup.Formatter;
import org.domi.furnace.api.text.markup.Placeholder;
import org.domi.furnace.api.text.markup.TagResolver;
import org.domi.furnace.api.text.markup.TextMarkup;

public final class CustomTags {

    static Text report(int coins, double ratio) {
        TagResolver tags = TagResolver.builder()
                .resolver(Placeholder.styling("warn", NamedTextColor.RED))   // <warn>…</warn>
                .resolver(Formatter.number("coins", coins))                  // <coins:'#,###'>
                .resolver(Formatter.number("ratio", ratio))
                .resolver(Formatter.date("today", LocalDate.now()))          // <today:'yyyy-MM-dd'>
                .resolver(Formatter.choice("count", coins))                  // <count:'0#없음|1#하나|1<여러 개'>
                .build();
        return TextMarkup.markup().deserialize(
                "<coins:'#,###'> 코인, <ratio:'0.0'>% <today:'yyyy-MM-dd'> <warn>주의</warn>", tags);
    }
}
```

`TagResolver.resolver(name, (args, ctx) -> Tag)` 로 인자를 받는 태그를 직접 만들 수 있습니다. 태그 이름은 영문 소문자, 숫자, `_ ! ? -` 만 사용합니다. `Placeholder.parsed` 는 값 안의 태그까지 해석하므로, 플레이어가 입력한 글에는 반드시 `Placeholder.unparsed` 를 사용하세요.

## 다른 형식으로 변환하기

| 형식 | 사용할 클래스 |
|---|---|
| `&a`·`§a` 레거시 | `LegacyTextSerializer.ampersand()`·`section()` |
| 색 없는 글자 | `PlainTextSerializer.plain()` |
| 콘솔 ANSI 색 | `AnsiTextSerializer.detected()` |
| 바닐라 JSON | `JsonTextSerializer.json()` |

이 클래스들은 모두 `serialize(text)`·`deserialize(string)` 메서드를 제공합니다. 바닐라 JSON 문자열만 필요하면 `text.toJson()`, 색을 뺀 평문은 `text.plainText()` 로 바로 얻습니다.

## 번역

플러그인 문구를 플레이어가 설정한 게임 언어로 보여 줄 수 있습니다. jar 안의 `lang/en_us.properties`, `lang/ko_kr.properties` 같은 파일에 `키=문구` 형식으로 번역을 적어 두고 불러오면 됩니다.

```java
import java.util.Locale;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;

public final class Localized extends FurnacePlugin {

    @Override
    public void onEnable() {
        // 데이터 폴더에 같은 파일이 있으면(운영자가 수정한 것) 그 파일을, 없으면 jar 안의 파일을 읽는다
        server().translations().load(this, "lang/{locale}.properties", Locale.US, Locale.US, Locale.KOREA);
    }

    void greet(Player player) {
        // 받는 플레이어의 언어로 번역되어 전달된다. 문구는 바닐라처럼 "%s 님, 반갑습니다" 형태로 인자를 받는다
        player.sendMessage(Text.translatable("localized.greet", Text.text(player.name())));
    }
}
```

서버는 메시지를 보내기 직전에 받는 플레이어마다 번역을 적용합니다. 플러그인이 비활성화되면 그 플러그인의 번역 데이터도 함께 제거됩니다.

파일 대신 코드로 문구를 넣거나, 어느 언어로 보일지 직접 펼쳐 볼 수도 있습니다.

```java
import java.util.Locale;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.translation.TranslationStore;

public final class CodeTranslations extends FurnacePlugin {

    @Override
    public void onEnable() {
        TranslationStore store = TranslationStore.create(Locale.US)
                .register(Locale.US, "shop.title", "Shop")
                .register(Locale.KOREA, "shop.title", "상점");
        server().translations().register(this, store);
        // 콘솔 로그 등에서 특정 언어의 결과가 필요할 때
        Text korean = server().translations().render(Text.translatable("shop.title"), Locale.KOREA);
        logger().info(korean.plainText());
    }
}
```

`translatableWithFallback(key, fallback)` 은 클라이언트가 키를 모를 때 보일 글을 함께 보냅니다. 문구 형식은 기본이 바닐라의 `%s` 형식이며, `TranslationStore.Format.MESSAGE_FORMAT` 을 선택하면 `{0}` 형식을 쓸 수 있습니다.

## 화면 연출

플레이어, 콘솔, 여러 명의 묶음은 모두 `Audience` 입니다. 대상이 받을 수 없는 연출(예: 콘솔에 제목 보내기)은 오류 없이 무시됩니다.

```java
import java.time.Duration;
import org.domi.furnace.api.audience.Audience;
import org.domi.furnace.api.audience.Sound;
import org.domi.furnace.api.audience.Title;
import org.domi.furnace.api.bossbar.BossBar;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.scoreboard.Sidebar;
import org.domi.furnace.api.text.NamedTextColor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.ParticleEffect;

public final class RoundStart extends FurnacePlugin {

    private final BossBar timer = BossBar.of(Text.text("남은 시간"), 1f, BossBar.Color.YELLOW, BossBar.Overlay.NOTCHED_10);
    private final Sidebar board = Sidebar.of(Text.text("점수", NamedTextColor.GOLD));

    void start() {
        Audience everyone = Audience.audience(server().onlinePlayers());
        everyone.showTitle(Title.title(Text.text("시작!"), Text.text("3분 동안 버티세요"),
                new Title.Times(5, 40, 10)));
        everyone.playSound(Sound.sound("entity.ender_dragon.growl", Sound.Source.HOSTILE, 1f, 1.2f));
        everyone.showBossBar(timer);
        everyone.showSidebar(board.lines(Text.text("빨강 0"), Text.text("파랑 0")));
        everyone.sendPlayerListHeaderAndFooter(Text.text("미니게임"), Text.text("라운드 1"));
    }

    void tick(float left, Player scorer) {
        timer.progress(left);                         // 값만 바꾸면 보고 있는 모든 플레이어에게 반영된다
        board.line(0, Text.text("빨강 1"));
        scorer.sendActionBar(Text.text("+1점", NamedTextColor.GREEN));
        var at = scorer.location();
        scorer.spawnParticle(ParticleEffect.of("minecraft:happy_villager"), at.x(), at.y() + 2, at.z(),
                12, 0.4, 0.4, 0.4, 0, false);
    }
}
```

| 기능 | 사용 방법 |
|---|---|
| 채팅·액션바 | `sendMessage`·`sendActionBar` |
| 제목 | `showTitle(Title)`·`clearTitle()`·`resetTitle()` |
| 소리 | `playSound(sound)`(해당 플레이어의 위치)·`playSound(sound, x, y, z)`·`playSound(sound, entity, seed)`·`stopSound(...)`·`stopAllSounds()`. 월드 전체에 들리게 하려면 `world.playSound(...)` 를 사용합니다 |
| 입자 | `spawnParticle(effect, …)`(해당 플레이어에게만)·`world.spawnParticle(effect, 받는 플레이어들, …)`. 먼지·블록·아이템 같은 옵션은 `ParticleEffect` 의 레코드로 지정합니다 |
| 보스바 | `BossBar` 하나를 여러 플레이어에게 `showBossBar` 로 보여 줍니다. 이름·진행도·색·모양을 바꾸면 즉시 반영됩니다 |
| 사이드바 | `Sidebar` 는 제목과 최대 15줄로 이루어지며, 오른쪽의 점수 숫자 없이 글만 표시됩니다 |
| 탭 목록 | `sendPlayerListHeaderAndFooter(header, footer)` |
| 책 | `openBook(title, author, pages)` 로 서명된 책 화면을 엽니다 |

소리 이름이 리소스 키 규칙에 맞는지는 `Sound.isValidKey(key)` 로 확인합니다. `Audience.audience(members)` 로 묶은 대상에게 보내면 같은 메시지는 한 번만 만들어집니다. 점수판·팀·지도는 [점수판·보스바·지도](api:scoreboards)를 참고하세요.

## 글의 구조

`Text` 는 내용(`Content`: 글자·번역·키 바인드·점수·선택자·NBT), 서식(`Style`), 자식으로 이루어집니다. 직접 살펴봐야 할 때는 `forEachSegment`·`Texts` 의 도구를 사용합니다. 꾸밈의 켜짐·꺼짐·미지정은 `TriState` 로 나타냅니다.

번역을 직접 다루려면 `Translator`(키와 언어를 받아 문구를 돌려줌), 전역 등록 창구 `Translators`, 저장소만으로 렌더링하는 `GlobalRenderer`, 서버의 `TranslationService` 를 사용합니다. 마크업 태그를 만들 때 인자는 `ArgumentQueue` 로, 해석 문맥은 `Context` 로 받습니다.

## 관련 레퍼런스

- [글자](ref:text) — `Text`·`Style`·`TextColor`·`ClickEvent`·`HoverEvent`·`TextMarkup`·`TextTemplate`·직렬화·번역
- [대상](ref:audience) — `Audience`·`Sound`·`Title`
- [보스바](ref:bossbar)·[사이드바](ref:scoreboard)·[입자](ref:particle)
