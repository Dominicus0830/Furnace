// Paper 가 서버 jar 에 싣고 있어 Paper/Bukkit 플러그인이 libraries 선언 없이 기대는 라이브러리 목록(H4 묶음 B, 사용자 결정 4·5).
// plugins/bukkit-plugins/ 에 그 라이브러리를 쓰는 플러그인이 있을 때만 준비해 공유 로더(SharedLibraryLoader)에 붙인다.
//  - Guava(+failureaccess)·SnakeYAML·JOML(2026-11-24, 호환 계층이 늘 기대고 Mth 정적 필드가 닿는다) 은 서버 jar 에 jar 그대로 싣는다(bundled, 사용자 결정 5 정정 2026-11-12). 내려받지 않고 서버 jar 에서 캐시로 꺼낸다.
//    패키지 이름은 바꾸지 않는다(재배치 없음 — 플러그인이 com.google.common·org.yaml.snakeyaml 을 그대로 쓴다). 서버 로더에는 풀지 않는다.
//    서버 jar 에 없으면(gradle 개발 실행·시험) 예전처럼 Maven Central 에서 받는다. 나머지(Adventure 포함)는 필요할 때 받는다.
//  - 버전·sha256 은 코드에 고정한다. 바닐라 1.21.1 서버 jar 의 META-INF/libraries.list 에 있는 것(Guava·fastutil·JOML·commons-*·log4j-api,
//    그리고 Mojang 저장소에만 있는 Brigadier·authlib·DataFixerUpper)은 Mojang 이 적은 sha256 을 그대로 쓰고, 나머지(Adventure·SnakeYAML·BungeeChat 등)는
//    Maven Central 의 jar 를 받아 잰 값이다(2026-11-08). 다른 바이트는 받지도 쓰지도 않는다.
//  - 저장소는 Maven Central, Mojang 라이브러리 3개만 libraries.minecraft.net(plugins.compat.libraries.mojang=false 면 빼고 경고).
//  - 묶음(Group)마다 "이 패키지 이름이 플러그인 클래스에 보이면 필요하다"는 표지가 있다. needed 모드는 그 표지가 보이는 묶음만 받는다.
package org.domi.furnace.server.plugin.library;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.domi.furnace.api.plugin.PluginDescription.Library;

public final class ServerLibraries {

    /** 바닐라·Paper 가 Mojang 라이브러리를 받는 저장소. */
    public static final URI MOJANG = URI.create("https://libraries.minecraft.net/");

    public enum Repo {
        CENTRAL("Maven Central"), MOJANG("Mojang library repository (libraries.minecraft.net)");

        public final String label;

        Repo(String label) { this.label = label; }
    }

    /**
     * jar 하나: 좌표·고정 sha256·저장소. bundled 면 서버 jar 의 {@value #BUNDLE_DIR} 에 jar 그대로 실려 있어 내려받지 않고 꺼낸다
     * (서버 jar 에 없을 때만 repo 에서 받는다).
     */
    public record Artifact(Library library, Repo repo, boolean bundled) {
        public Artifact(String coordinate, String sha256, Repo repo) { this(new Library(coordinate, sha256), repo, false); }

        public Artifact(String coordinate, String sha256, Repo repo, boolean bundled) { this(new Library(coordinate, sha256), repo, bundled); }

        /** 서버 jar 안 자원 이름: {@code META-INF/furnace/libraries/<아티팩트>-<버전>.jar}. */
        public String bundleResource() { return BUNDLE_DIR + library.artifact() + "-" + library.version() + ".jar"; }

        public String coordinate() { return library.coordinate(); }

        public String sha256() { return library.sha256(); }
    }

    /**
     * 함께 받는 jar 묶음. markers 중 하나라도 플러그인 클래스 파일에 보이면(슬래시·점 표기 모두) 필요한 것으로 본다. requires 는 이 묶음이 기대는 다른 묶음.
     */
    public record Group(String id, String description, List<Artifact> artifacts, List<String> markers, List<String> requires) {
        public Group {
            artifacts = List.copyOf(artifacts);
            markers = List.copyOf(markers);
            requires = List.copyOf(requires);
        }

        public boolean mojang() { return artifacts.stream().anyMatch(a -> a.repo() == Repo.MOJANG && !a.bundled()); }

        /** 모든 jar 가 서버 jar 에 실려 있다. */
        public boolean bundled() { return artifacts.stream().allMatch(Artifact::bundled); }
    }

    /** 서버 jar 에 실린 라이브러리 jar 자리(fatJar 가 채운다). */
    public static final String BUNDLE_DIR = "META-INF/furnace/libraries/";
    /** 서버 jar 에 실려 있다(bundled). */
    private static final boolean B = true;

    private static final Repo C = Repo.CENTRAL;
    private static final Repo M = Repo.MOJANG;

    /** 기본 목록(Paper 1.20.1 의 META-INF/libraries.list 와 같은 판). 순서는 로그·문서 순서다. */
    public static final ServerLibraries DEFAULT = new ServerLibraries(List.of(
            new Group("guava", "Google Guava", List.of(
                    new Artifact("com.google.guava:guava:31.1-jre", "a42edc9cab792e39fe39bb94f3fca655ed157ff87a8af78e1d6ba5b07c4a00ab", C, B),
                    new Artifact("com.google.guava:failureaccess:1.0.1", "a171ee4c734dd2da837e4b16be9df4661afab72a41adaf31eb84dfdaf936ca26", C, B)),
                    List.of("com/google/common/", "com/google/thirdparty/"), List.of()),
            new Group("adventure", "Kyori Adventure (API, MiniMessage, serializers)", List.of(
                    new Artifact("net.kyori:adventure-api:4.14.0", "1d4cc85babc49917469362fdb4bcd28efbc81c86e52bf473d167ee97c0ec5c76", C),
                    new Artifact("net.kyori:adventure-key:4.14.0", "0b2bd74353932595c857af7d637210fb7819dfb1fc5b52a04eefb938ea847972", C),
                    new Artifact("net.kyori:examination-api:1.3.0", "c9237ffecb05428f6eff86216246ac70ce0b47b04c08ea7ca35020fde57f8492", C),
                    new Artifact("net.kyori:examination-string:1.3.0", "7d01fc25a4bb3af0e1662685455f4541fbf4626216ea5846e455c1491e156b8c", C),
                    new Artifact("net.kyori:adventure-text-minimessage:4.14.0", "b51364a8d0613331d488c8055491ea180f4d84b60401fd348deeda1a4ff6f8c8", C),
                    new Artifact("net.kyori:adventure-text-serializer-json:4.14.0", "62d15c970c8f336890f11f0f7492c7c01016bcd2b186356435c155cbdf609ccb", C),
                    new Artifact("net.kyori:adventure-text-serializer-gson:4.14.0", "15b4bc3b0ec6c4ebe722889fb8be586ad3db1e7f88c4e8c72d3ff43e8ceccd18", C),
                    new Artifact("net.kyori:adventure-text-serializer-legacy:4.14.0", "47a98f816c9d3bd9fb5746a7b3333984621c0be44506b0d7a9a21fabfe9dad8f", C),
                    new Artifact("net.kyori:adventure-text-serializer-plain:4.14.0", "db1d114b50f76c1b1d433dce42e5217a6bf35acdc2842161afb8ca9cfd9ec900", C),
                    new Artifact("net.kyori:adventure-text-serializer-ansi:4.14.0", "71ea80a792c5cd51d3478a28a67c2acb65476448fd04490a68e5d514a2ffb339", C),
                    new Artifact("net.kyori:ansi:1.0.3", "26239e8fd349d6a166d7c73623518b44dbac819b80530546724cb20ee5e38243", C),
                    new Artifact("net.kyori:adventure-text-logger-slf4j:4.14.0", "fedde3ed2151d2b5d25e77cbe16333f69f615daa49a2b0c6d5e09d6e24ba140d", C)),
                    List.of("net/kyori/adventure/", "net/kyori/examination/"), List.of()),
            // Paper 가 서버 jar 에 싣는 Configurate. 플러그인이 설정 파일을 읽을 때 그대로 쓴다(CrazyCrates 2026-12-25 실측).
            new Group("configurate", "Configurate (config loader, shipped by Paper)", List.of(
                    new Artifact("org.spongepowered:configurate-core:4.1.2", "bd6a7bae8b01ccccc24119f6db32f5b1bf7ca33de6586f6d9b8ecd26afe146ac", C),
                    new Artifact("org.spongepowered:configurate-yaml:4.1.2", "01bc57ca7bf5995a6c085f71c6c3bb37809737f0bf423da99b4b8cf2721b732b", C),
                    new Artifact("io.leangen.geantyref:geantyref:1.3.11", "c26274474b3844bcdb7d83cf73a785366f84b453bc17a191cfa4f8fc3e022234", C)),
                    List.of("org/spongepowered/configurate/", "io/leangen/geantyref/"), List.of()),
            new Group("snakeyaml", "SnakeYAML", List.of(
                    new Artifact("org.yaml:snakeyaml:2.0", "880c9d896e4b74a06c549c15ca496450165d6909fa15d7e662bee8f6a66d7afa", C, B)),
                    List.of("org/yaml/snakeyaml/"), List.of()),
            // Paper 는 1.20-R0.1-deprecated+build.14 를 싣지만 그 판은 Maven Central 에 없어 같은 판의 정식 1.20-R0.1 을 받는다.
            new Group("bungeecord-chat", "BungeeCord Chat (Spigot chat components)", List.of(
                    new Artifact("net.md-5:bungeecord-chat:1.20-R0.1", "2468cc1270a5c14752e38d094c0c601b743bec3538325ce347ef1b9d915ca01c", C)),
                    // net.md_5.bungee.api.ChatColor(헥스 색) 만 쓰는 플러그인도 많다 — api/ 전체를 표지로. ChatColor·ComponentBuilder 등이 Guava Preconditions 를 쓴다
                    List.of("net/md_5/bungee/api/", "net/md_5/bungee/chat/"), List.of("guava")),
            new Group("json-simple", "json-simple", List.of(
                    new Artifact("com.googlecode.json-simple:json-simple:1.1.1", "4e69696892b88b41c55d49ab2fdcc21eead92bf54acc588c0050596c3b75199c", C)),
                    List.of("org/json/simple/"), List.of()),
            new Group("joml", "JOML", List.of(
                    new Artifact("org.joml:joml:1.10.5", "cac9f22f83a7aa33eebda73c16ff5261e3cb4911b6bafcf4c79ea486099d0c9a", C, B)),
                    List.of("org/joml/"), List.of()),
            new Group("fastutil", "fastutil", List.of(
                    new Artifact("it.unimi.dsi:fastutil:8.5.9", "9578bf2a1700cf20d21746a2ee89e57ba1abbd37fa9feda68ff5e9a28473a7f9", C)),
                    List.of("it/unimi/dsi/fastutil/"), List.of()),
            new Group("commons-lang3", "Apache Commons Lang 3", List.of(
                    new Artifact("org.apache.commons:commons-lang3:3.12.0", "d919d904486c037f8d193412da0c92e22a9fa24230b9d67a57855c5c31c7e94e", C)),
                    List.of("org/apache/commons/lang3/"), List.of()),
            // 옛 Bukkit API 가 싣던 commons-lang 2.x(org.apache.commons.lang.Validate 등). Paper·Spigot 서버 classpath 에 있어
            // ProtocolLib 같은 오래된 플러그인이 그대로 쓴다. commons-lang3 와 패키지가 다르다(lang/ 대 lang3/).
            new Group("commons-lang", "Apache Commons Lang 2.x (bundled by the old Bukkit API)", List.of(
                    new Artifact("commons-lang:commons-lang:2.6", "50f11b09f877c294d56f24463f47d28f929cf5044f648661c0f0cfbae9a2f49c", C)),
                    List.of("org/apache/commons/lang/"), List.of()),
            new Group("commons-io", "Apache Commons IO", List.of(
                    new Artifact("commons-io:commons-io:2.11.0", "961b2f6d87dbacc5d54abf45ab7a6e2495f89b75598962d8c723cea9bc210908", C)),
                    List.of("org/apache/commons/io/"), List.of()),
            new Group("commons-codec", "Apache Commons Codec (shipped by Paper)", List.of(
                    new Artifact("commons-codec:commons-codec:1.11", "e599d5318e97aa48f42136a2927e6dfa4e8881dff0e6c8e3109ddbbff51d7b7d", C)),
                    List.of("org/apache/commons/codec/"), List.of()),
            // 바닐라가 서버 정보(기계 사양)를 볼 때 쓰는 OSHI 와 그 의존 JNA. 사양을 보여 주는 플러그인이 그대로 쓴다(AxGraves 2026-12-25 실측)
            new Group("jna", "Java Native Access (shipped by Paper)", List.of(
                    new Artifact("net.java.dev.jna:jna:5.12.1", "91a814ac4f40d60dee91d842e1a8ad874c62197984403d0e3c30d39e55cf53b3", C),
                    new Artifact("net.java.dev.jna:jna-platform:5.12.1", "8ce969116cac95bd61b07a8d5e07174b352e63301473caac72c395e3c08488d2", C)),
                    List.of("com/sun/jna/"), List.of()),
            new Group("oshi", "OSHI (system information, shipped by Paper)", List.of(
                    new Artifact("com.github.oshi:oshi-core:6.2.2", "efbca93df18f3eb16964a92d8342f0674dd5d90da575ef8e04ef2e4eabec6910", C)),
                    List.of("oshi/hardware/", "oshi/software/", "oshi/util/"), List.of("jna")),
            // Paper 1.20.1 이 서버 jar 에 싣는 maven-artifact(버전 비교 ComparableVersion 등, Paper 라이브러리 로더가 쓴다)와 그 의존 plexus-utils.
            // FancyHolograms·FancyNpcs 가 업데이트 확인에 그대로 쓴다(2026-12-21 실측)
            new Group("maven-artifact", "Apache Maven Artifact (version comparison, shipped by Paper)", List.of(
                    new Artifact("org.apache.maven:maven-artifact:3.8.5", "91172bc294d6eab02fc9f45f4ea01fd0e418962d128cf489abea7b6957d988ee", C),
                    new Artifact("org.codehaus.plexus:plexus-utils:3.3.0", "76d174792540e2775af94d03d10fb2d3c776e2cd0ac0ebf427d3e570072bb9ce", C)),
                    List.of("org/apache/maven/artifact/"), List.of("commons-lang3")),
            // Paper 처럼 log4j-core 위에서: 플러그인이 루트 로거를 core Logger 로 바꿔 필터·어펜더를 단다(AuthMe·DiscordSRV 등). 호환 계층이 서버 로그 허브에 잇는다
            // (compat.log.Log4jServerBridge — 서버 로그가 log4j 루트의 필터·어펜더를 지나고, 플러그인 log4j 로그는 서버 콘솔·파일로).
            new Group("log4j", "Log4j (API, core and iostreams as shipped by Paper, joined to the server log)", List.of(
                    new Artifact("org.apache.logging.log4j:log4j-api:2.19.0", "5ccb24ad9f92e768d0bc456d3061a737951262df803e004d2cad096b75a88d60", C),
                    new Artifact("org.apache.logging.log4j:log4j-core:2.19.0", "b4a1796fab7bfc36df015c1b4052459147997e8d215a7199d71d05f9e747e4f4", C),
                    new Artifact("org.apache.logging.log4j:log4j-iostreams:2.19.0", "e5c1c4c4160b90e0abe6dfee97124bfb4c08472ae233e2168af5f8e6023b2bc5", C)),
                    List.of("org/apache/logging/log4j/"), List.of()),
            // Paper 1.20.1 이 서버 jar 에 싣는 JDBC 드라이버 둘(META-INF/libraries.list 의 sha256 그대로, N2b-6). 플러그인이 Class.forName("org.sqlite.JDBC") 처럼
            // 이름으로만 찾아도(FAWE 기록 DB) 점 표기 표지로 잡힌다.
            new Group("sqlite-jdbc", "SQLite JDBC driver (shipped by Paper)", List.of(
                    new Artifact("org.xerial:sqlite-jdbc:3.42.0.0", "53174d76087bb73cc29db9c02766fb921fd7fc652f7952f3609e0018e3dd5ded", C)),
                    // 드라이버 이름 없이 주소만 쓰는 플러그인도 있다(DriverManager.getConnection("jdbc:sqlite:…"), SimpleLogin 2026-12-21) — 주소 앞머리도 표지
                    // 실행 중에 스스로 라이브러리를 받는 플러그인은 jar 에 좌표 이름만 있다(SayanVanish 의 StickyNote) — Paper 는 드라이버가 늘 있다
                    List.of("org/sqlite/", "jdbc:sqlite:", "sqlite-jdbc"), List.of()),
            new Group("mysql-connector-j", "MySQL JDBC driver (shipped by Paper)", List.of(
                    new Artifact("com.mysql:mysql-connector-j:8.0.33", "e2a3b2fc726a1ac64e998585db86b30fa8bf3f706195b78bb77c5f99bf877bd9", C)),
                    List.of("com/mysql/cj/", "com/mysql/jdbc/", "jdbc:mysql:", "mysql-connector-j"), List.of()),
            new Group("brigadier", "Mojang Brigadier", List.of(
                    new Artifact("com.mojang:brigadier:1.1.8", "cf65afa612fffbe4dc976115dac0312f48b9c84b3ddaf58bec8018a9454440d7", M)),
                    // Paper Brigadier 명령 API(Commands·CommandSourceStack·CustomArgumentType)만 보이는 플러그인도 Brigadier 트리를 만든다
                    List.of("com/mojang/brigadier/", org.domi.furnace.server.plugin.CompatPackages.paperBrigadierPackage()), List.of()),
            new Group("authlib", "Mojang authlib (GameProfile, Property)", List.of(
                    new Artifact("com.mojang:authlib:4.0.43", "697043d19e0b84b04f011dbec1bec3d80c04d8c468e7e4c6b221c0183bc1c0ef", M)),
                    List.of("com/mojang/authlib/"), List.of("guava", "commons-io", "commons-lang3")),
            // 바닐라·Paper 가 싣는 com.mojang:logging(LogUtils.getLogger 등 — slf4j 위에 있다). Veinminer 가 그대로 쓴다(2026-12-21 실측)
            new Group("mojang-logging", "Mojang logging (LogUtils)", List.of(
                    new Artifact("com.mojang:logging:1.1.1", "c1756eaf0685da94142bacc84309bb7ccddf65e004638c3299ab645710b5938c", M)),
                    List.of("com/mojang/logging/"), List.of()),
            new Group("datafixerupper", "Mojang DataFixerUpper (Codec, DynamicOps)", List.of(
                    new Artifact("com.mojang:datafixerupper:6.0.8", "6e38e9fc5404be7e45189aa14ca6058bc85df20d6760a212b6d48e666abf0fef", M)),
                    List.of("com/mojang/serialization/", "com/mojang/datafixers/"), List.of("guava", "fastutil")),
            // commons-logging API 는 Paper 처럼 jcl-over-slf4j 로(HttpClient 가 쓴다)
            new Group("httpclient", "Apache HttpClient (shipped by Paper)", List.of(
                    new Artifact("org.apache.httpcomponents:httpclient:4.5.13", "6fe9026a566c6a5001608cf3fc32196641f6c1e5e1986d1037ccdbd5f31ef743", C),
                    new Artifact("org.apache.httpcomponents:httpcore:4.4.14", "f956209e450cb1d0c51776dfbd23e53e9dd8db9a1298ed62b70bf0944ba63b28", C),
                    new Artifact("org.slf4j:jcl-over-slf4j:1.7.32", "60f3bda5922e3912889cca1311d1b227753610bf60cb4e5e914e8b2eaa0326b4", C)),
                    List.of("org/apache/http/", "org/apache/commons/logging/"), List.of("commons-codec")),
            // Paper 가 싣는 나머지(쓰는 플러그인은 드물지만 Paper 에서는 늘 보인다)
            new Group("protobuf", "Protocol Buffers (shipped by Paper)", List.of(
                    new Artifact("com.google.protobuf:protobuf-java:3.21.9", "1b78b4a76a71512debfdff8f8fc5aef6bfd459f65758fecf7aff245e6e6301e4", C)),
                    List.of("com/google/protobuf/"), List.of()),
            // 로그 큐
            new Group("disruptor", "LMAX Disruptor (shipped by Paper)", List.of(
                    new Artifact("com.lmax:disruptor:3.4.4", "1524ed31f13bcabee1b6146e67be30c6317cb94fcd0c7c2f7c7a1f3e82087c51", C)),
                    List.of("com/lmax/disruptor/"), List.of()),
            // 주석·표준 인터페이스
            new Group("annotations", "Annotation libraries (shipped by Paper)", List.of(
                    new Artifact("com.google.code.findbugs:jsr305:3.0.2", "766ad2a0783f2687962c8ad74ceecc38a28b9f72a2d085ee438b7813e928d0c7", C),
                    new Artifact("org.checkerframework:checker-qual:3.12.0", "ff10785ac2a357ec5de9c293cb982a2cbb605c0309ea4cc1cb9b9bc6dbe7f3cb", C),
                    new Artifact("com.google.j2objc:j2objc-annotations:1.3", "21af30c92267bd6122c0e0b4d20cccb6641a37eaf956c6540ec471d584e64a7b", C),
                    new Artifact("javax.inject:javax.inject:1", "91c77044a50c481636c32d916fd89c9118a72195390452c81065080f957de7ff", C)),
                    List.of("javax/annotation/", "org/checkerframework/", "com/google/j2objc/", "javax/inject/"), List.of()),
            // 콘솔 색
            new Group("jansi", "Jansi (shipped by Paper)", List.of(
                    new Artifact("org.fusesource.jansi:jansi:2.4.0", "6cd91991323dd7b2fb28ca93d7ac12af5a86a2f53279e2b35827b30313fd0b9f", C),
                    new Artifact("org.jline:jline-terminal-jansi:3.21.0", "dc7a0b2f1577623048c514615ca14dd81e3220fc97ff1ea44b7d230ad830beec", C)),
                    List.of("org/fusesource/jansi/", "org/jline/terminal/impl/jansi/"), List.of()),
            // 명령줄 인자
            new Group("jopt-simple", "JOpt Simple (shipped by Paper)", List.of(
                    new Artifact("net.sf.jopt-simple:jopt-simple:5.0.4", "df26cc58f235f477db07f753ba5a3ab243ebe5789d9f89ecf68dd62ea9a66c28", C)),
                    List.of("joptsimple/"), List.of()),
            // 콘솔 어펜더
            new Group("terminalconsoleappender", "TerminalConsoleAppender (shipped by Paper)", List.of(
                    new Artifact("net.minecrell:terminalconsoleappender:1.3.0", "1afea1bca095068f7f4483f061feed94753be34233ddb0df9ec380fc14d5a985", C)),
                    List.of("net/minecrell/terminalconsole/"), List.of("log4j")),
            // Paper 플러그인 로더의 MavenLibraryResolver 가 받는 타입(호환 계층의 서명에 있다)과 Paper 가 싣는 해석기 전체
            new Group("maven-resolver", "Apache Maven Resolver (shipped by Paper)", List.of(
                    new Artifact("org.apache.maven.resolver:maven-resolver-api:1.7.3", "068bdab0cb4534cf8fa5e8b26e23898f26393e0e20c97c3a1a6b59ce86a9acdb", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-spi:1.7.3", "26df4115fb0a33770ca00166a197ba95d378296a5ac86d2a4253747498f7a1a9", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-util:1.7.3", "62839a6a3df08b6d5a98edce8fc26840a3f6e849e58618cd0917c0d4a3381e04", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-impl:1.6.3", "17aaebe6e3e59df8cb5b4ec210196f7084637312b9bc4ff14cb77ad1ae3c381b", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-connector-basic:1.7.3", "29beb02541adb82873d7bdeed2aaea03eaf3123720dbd1b5d96d058849364c66", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-transport-http:1.7.3", "558cbdf4d76f7cf3699b59fb22fd65614870e19b42983585b42ce84f336b348f", C),
                    new Artifact("org.apache.maven:maven-resolver-provider:3.8.5", "4b9f827efb393696431978dc0354651f1a95d4c52ba07c92d830efe5dc9b1012", C),
                    new Artifact("org.apache.maven:maven-model:3.8.5", "7c9eeb30ac1941ea9bdf76c08c162ed98c005913e5bff66de3f1027a304546dc", C),
                    new Artifact("org.apache.maven:maven-model-builder:3.8.5", "6bcd688b4700bc0d9046c531c316e75674f53b345d4432d6a7f62812b2424bef", C),
                    new Artifact("org.apache.maven:maven-builder-support:3.8.5", "a205eaa76609ae0039bf38fe9a9c024c646eded05d176effbef524f04a2c2761", C),
                    new Artifact("org.apache.maven:maven-repository-metadata:3.8.5", "24d89a1b23dc0427ac67895a741802fd23897bdf135d87fe586d718b38a3e924", C),
                    new Artifact("org.codehaus.plexus:plexus-interpolation:1.26", "b3b5412ce17889103ea564bcdfcf9fb3dfa540344ffeac6b538a73c9d7182662", C),
                    new Artifact("org.eclipse.sisu:org.eclipse.sisu.inject:0.3.5", "c5994010bcdce1d2bd603a4d50c47191ddbd7875d1157b23aaa26d33c82fda13", C)),
                    List.of("org/eclipse/aether/", "org/apache/maven/model/", "org/apache/maven/repository/", "org/eclipse/sisu/", "org/codehaus/plexus/interpolation/"), List.of("maven-artifact", "httpclient"))));

    private final Map<String, Group> groups = new LinkedHashMap<>();

    public ServerLibraries(List<Group> groups) {
        for (Group g : groups) {
            if (this.groups.putIfAbsent(g.id(), g) != null) throw new IllegalArgumentException("duplicate group id: " + g.id());
        }
        for (Group g : groups) {
            for (String r : g.requires()) if (!this.groups.containsKey(r)) throw new IllegalArgumentException(g.id() + " requires a group that does not exist: " + r);
        }
    }

    public Collection<Group> groups() { return groups.values(); }

    public Group group(String id) { return groups.get(id); }

    /** ids 와 그것들이 요구하는 묶음까지(목록 순서). 모르는 이름은 무시한다. */
    public List<Group> closure(Collection<String> ids) {
        Set<String> want = new LinkedHashSet<>();
        ArrayList<String> stack = new ArrayList<>(ids);
        while (!stack.isEmpty()) {
            String id = stack.remove(stack.size() - 1);
            Group g = groups.get(id);
            if (g == null || !want.add(id)) continue;
            stack.addAll(g.requires());
        }
        List<Group> out = new ArrayList<>();
        for (Group g : groups.values()) if (want.contains(g.id())) out.add(g);
        return out;
    }

    /**
     * 플러그인 jar 의 클래스 파일에 표지가 보이는 묶음 이름(목록 순서). 상수 풀의 클래스 이름(슬래시)과 리플렉션 문자열(점) 모두 센다.
     * skip 에 든 묶음(부트스트래퍼가 이미 준비를 시도한 것)은 다시 보지 않는다. jar 안에 든 jar(LuckPerms 의 {@code luckperms-bukkit.jarinjar}
     * 처럼 플러그인이 자기 로더로 여는 것, 이름이 .jar·.jarinjar)도 {@value #MAX_NESTED_DEPTH}단계까지 같이 훑는다 — 바깥 로더 클래스에는
     * 표지가 없고 안쪽 클래스가 Paper 가 싣는 Guava 를 바로 쓴다.
     */
    static final int MAX_NESTED_DEPTH = 2;

    private static boolean isNestedJar(String name) { return name.endsWith(".jar") || name.endsWith(".jarinjar"); }

    private static void scanNested(InputStream raw, List<Group> todo, List<String[]> needles, Set<String> found, int depth) throws IOException {
        java.util.zip.ZipInputStream zin = new java.util.zip.ZipInputStream(raw);   // 바깥 스트림은 부른 쪽이 닫는다
        java.util.zip.ZipEntry e;
        while (found.size() < todo.size() && (e = zin.getNextEntry()) != null) {
            if (e.isDirectory()) continue;
            if (e.getName().endsWith(".class")) match(zin.readAllBytes(), todo, needles, found);
            else if (depth < MAX_NESTED_DEPTH && isNestedJar(e.getName())) scanNested(new java.io.FilterInputStream(zin) {
                @Override public void close() {}   // 안쪽 jar 를 다 읽어도 바깥 zip 스트림은 열어 둔다
            }, todo, needles, found, depth + 1);
        }
    }

    private static void match(byte[] classBytes, List<Group> todo, List<String[]> needles, Set<String> found) {
        String text = new String(classBytes, StandardCharsets.ISO_8859_1);   // 바이트 그대로 — 이름은 ASCII 다
        for (int i = 0; i < todo.size(); i++) {
            Group g = todo.get(i);
            if (found.contains(g.id())) continue;
            for (String n : needles.get(i)) {
                if (text.contains(n)) {
                    found.add(g.id());
                    break;
                }
            }
        }
    }

    public Set<String> scan(Path jar, Set<String> skip) throws IOException {
        List<Group> todo = new ArrayList<>();
        for (Group g : groups.values()) if (!skip.contains(g.id())) todo.add(g);
        Set<String> found = new LinkedHashSet<>();
        if (todo.isEmpty()) return found;
        List<String[]> needles = new ArrayList<>();
        for (Group g : todo) {
            String[] n = new String[g.markers().size() * 2];
            for (int i = 0; i < g.markers().size(); i++) {
                String m = g.markers().get(i);
                n[2 * i] = m;
                n[2 * i + 1] = m.replace('/', '.');
            }
            needles.add(n);
        }
        try (JarFile jf = new JarFile(jar.toFile())) {
            var en = jf.entries();
            while (en.hasMoreElements() && found.size() < todo.size()) {
                JarEntry e = en.nextElement();
                if (e.isDirectory()) continue;
                String name = e.getName();
                if (name.endsWith(".class")) {
                    try (InputStream in = jf.getInputStream(e)) {
                        match(in.readAllBytes(), todo, needles, found);
                    }
                } else if (isNestedJar(name)) {
                    try (InputStream in = jf.getInputStream(e)) {
                        scanNested(in, todo, needles, found, 1);
                    }
                }
            }
        }
        // 목록 순서로
        Set<String> ordered = new LinkedHashSet<>();
        for (Group g : groups.values()) if (found.contains(g.id())) ordered.add(g.id());
        return ordered;
    }
}
