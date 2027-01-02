// Paper 가 서버 jar 에 싣고 있어 Paper/Bukkit 플러그인이 libraries 선언 없이 기대는 라이브러리 목록(H4 묶음 B, 사용자 결정 4·5).
// plugins/bukkit-plugins/ 에 그 라이브러리를 쓰는 플러그인이 있을 때만 준비해 공유 로더(SharedLibraryLoader)에 붙인다.
//  - Guava(+failureaccess)·SnakeYAML·JOML(2026-11-24, 호환 계층이 늘 기대고 Mth 정적 필드가 닿는다) 은 서버 jar 에 jar 그대로 싣는다(bundled, 사용자 결정 5 정정 2026-11-12). 내려받지 않고 서버 jar 에서 캐시로 꺼낸다.
//    패키지 이름은 바꾸지 않는다(재배치 없음 — 플러그인이 com.google.common·org.yaml.snakeyaml 을 그대로 쓴다). 서버 로더에는 풀지 않는다.
//    서버 jar 에 없으면(gradle 개발 실행·시험) 예전처럼 Maven Central 에서 받는다. 나머지(Adventure 포함)는 필요할 때 받는다.
//  - 버전·sha256 은 코드에 고정한다. 바닐라 1.21.4 서버 jar 의 META-INF/libraries.list 에 있는 것(Guava·fastutil·JOML·commons-*·log4j-api,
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

    /** 기본 목록(1.21.4). 순서는 로그·문서 순서다. */
    public static final ServerLibraries DEFAULT = new ServerLibraries(List.of(
            new Group("guava", "Google Guava", List.of(
                    new Artifact("com.google.guava:guava:33.3.1-jre", "4bf0e2c5af8e4525c96e8fde17a4f7307f97f8478f11c4c8e35a0e3298ae4e90", C, B),
                    new Artifact("com.google.guava:failureaccess:1.0.2", "8a8f81cf9b359e3f6dfa691a1e776985c061ef2f223c9b2c80753e1b458e8064", C, B)),
                    List.of("com/google/common/", "com/google/thirdparty/"), List.of()),
            new Group("adventure", "Kyori Adventure (API, MiniMessage, serializers)", List.of(
                    new Artifact("net.kyori:adventure-api:4.25.0", "8e281bf1357ff91af9783a6c24276b483d8154a7b3cab5b04e909e6bf5e72c9d", C),
                    new Artifact("net.kyori:adventure-key:4.25.0", "cec8f0abf642df0e627bf5a9fff6f17cbb620ea6fe05f2162b96cad1564d8857", C),
                    new Artifact("net.kyori:examination-api:1.3.0", "c9237ffecb05428f6eff86216246ac70ce0b47b04c08ea7ca35020fde57f8492", C),
                    new Artifact("net.kyori:examination-string:1.3.0", "7d01fc25a4bb3af0e1662685455f4541fbf4626216ea5846e455c1491e156b8c", C),
                    new Artifact("net.kyori:option:1.1.0", "97b69b4b17dfe02217c9131ad342564cbc9aebd04c75eb689639b5f78fd4b11c", C),
                    new Artifact("net.kyori:adventure-text-minimessage:4.25.0", "198f27c6f91e5e3271640650869fefdd6816d7b310b48cfa529b5f58e4a929a4", C),
                    new Artifact("net.kyori:adventure-text-serializer-json:4.25.0", "482b4aa218d7c879fcf57e5d0f9cc04db4b4d4b5679eb99b727f6104ed7fb982", C),
                    new Artifact("net.kyori:adventure-text-serializer-commons:4.25.0", "0cccad7f54db9a1ddc8164b282c1b4c49c2e9c76f682cbe2c9654161dc9ad395", C),
                    new Artifact("net.kyori:adventure-text-serializer-commons:4.25.0", "0cccad7f54db9a1ddc8164b282c1b4c49c2e9c76f682cbe2c9654161dc9ad395", C),
                    new Artifact("net.kyori:adventure-text-serializer-gson:4.25.0", "931f67959d46e0fe55b64ab9164e31b578b79235787f69d472b62865f97b7245", C),
                    new Artifact("net.kyori:adventure-text-serializer-legacy:4.25.0", "06f1525ebf17fb4f34c34f1b5262ade672705c1163f6a48b68a4e0314dfa6a13", C),
                    new Artifact("net.kyori:adventure-text-serializer-plain:4.25.0", "9453757a0a6c0dd9e4b5fcd254e82a7ea867f4cbe40377167f440c41ec6052ee", C),
                    new Artifact("net.kyori:adventure-text-serializer-ansi:4.25.0", "a1cae708e2a265d25b1eda3fe302c6d626de5f83bae8f766413cdbdfaeb513e6", C),
                    new Artifact("net.kyori:ansi:1.1.1", "b6c569e1a0925b9eeb349e12db35e2237556107e3336657e0b2ebde261d8afd7", C),
                    new Artifact("net.kyori:adventure-text-logger-slf4j:4.25.0", "bb1e9711df89fc94d1272cc97ddcad9c11084a4ded041a8e6c9ef6ae2a1a15cc", C)),
                    List.of("net/kyori/adventure/", "net/kyori/examination/"), List.of()),
            // Paper 가 서버 jar 에 싣는 Configurate. 플러그인이 설정 파일을 읽을 때 그대로 쓴다(CrazyCrates 2026-12-25 실측). Paper 는 4.2.0-SNAPSHOT 이지만
            // 스냅샷은 Maven Central 에 없어 정식 4.2.0 을 받는다 — 공개 메서드가 빠진 것은 없다(PatternSerializer 의 다리 메서드 하나만 다름, javap 대조).
            new Group("configurate", "Configurate (config loader, shipped by Paper)", List.of(
                    new Artifact("org.spongepowered:configurate-core:4.2.0", "06c1e9f7789a189af0c0156ebe9f469da7cc674233f43e8133c83131edd9f7e0", C),
                    new Artifact("org.spongepowered:configurate-yaml:4.2.0", "6294f085316188bffb71bb05ef36bf8755a288ed925c791952e1e8d7bfc8ba4c", C),
                    new Artifact("io.leangen.geantyref:geantyref:1.3.16", "7f1d591092d5142b6aaa7cf59f94c4c74d57dbeef03b2f8262949f8f36bac6e3", C)),
                    // option(net.kyori) 은 adventure 묶음에 있다
                    List.of("org/spongepowered/configurate/", "io/leangen/geantyref/"), List.of("adventure")),
            new Group("snakeyaml", "SnakeYAML", List.of(
                    new Artifact("org.yaml:snakeyaml:2.2", "1467931448a0817696ae2805b7b8b20bfb082652bf9c4efaed528930dc49389b", C, B)),
                    List.of("org/yaml/snakeyaml/"), List.of()),
            new Group("bungeecord-chat", "BungeeCord Chat (Spigot chat components)", List.of(
                    new Artifact("net.md-5:bungeecord-chat:1.20-R0.2", "5ea54c6a429331cc535f0bf912ce2aa1853b2f35e68e35d1ff3ef5e226e90596", C)),
                    // net.md_5.bungee.api.ChatColor(헥스 색) 만 쓰는 플러그인도 많다 — api/ 전체를 표지로. ChatColor·ComponentBuilder 등이 Guava Preconditions 를 쓴다
                    List.of("net/md_5/bungee/api/", "net/md_5/bungee/chat/"), List.of("guava")),
            new Group("json-simple", "json-simple", List.of(
                    new Artifact("com.googlecode.json-simple:json-simple:1.1.1", "4e69696892b88b41c55d49ab2fdcc21eead92bf54acc588c0050596c3b75199c", C)),
                    List.of("org/json/simple/"), List.of()),
            new Group("joml", "JOML", List.of(
                    new Artifact("org.joml:joml:1.10.8", "bf19510145178df82cd3bd37edd514c13f411531ec5545299fd3abcbc98fe7c2", C, B)),
                    List.of("org/joml/"), List.of()),
            new Group("fastutil", "fastutil", List.of(
                    new Artifact("it.unimi.dsi:fastutil:8.5.15", "cffeb6673bdf1e6e4377d684df2f55ac359cf5cf6df613e05e62deeea500936a", C)),
                    List.of("it/unimi/dsi/fastutil/"), List.of()),
            new Group("commons-lang3", "Apache Commons Lang 3", List.of(
                    new Artifact("org.apache.commons:commons-lang3:3.17.0", "6ee731df5c8e5a2976a1ca023b6bb320ea8d3539fbe64c8a1d5cb765127c33b4", C)),
                    List.of("org/apache/commons/lang3/"), List.of()),
            // 옛 Bukkit API 가 싣던 commons-lang 2.x(org.apache.commons.lang.Validate 등). Paper·Spigot 서버 classpath 에 있어
            // ProtocolLib 같은 오래된 플러그인이 그대로 쓴다. commons-lang3 와 패키지가 다르다(lang/ 대 lang3/).
            new Group("commons-lang", "Apache Commons Lang 2.x (bundled by the old Bukkit API)", List.of(
                    new Artifact("commons-lang:commons-lang:2.6", "50f11b09f877c294d56f24463f47d28f929cf5044f648661c0f0cfbae9a2f49c", C)),
                    List.of("org/apache/commons/lang/"), List.of()),
            new Group("commons-io", "Apache Commons IO", List.of(
                    new Artifact("commons-io:commons-io:2.17.0", "4aa4ca48f3dfd30b78220b7881d8cb93eac4093ec94361b6befa9487998a550b", C)),
                    List.of("org/apache/commons/io/"), List.of()),
            new Group("commons-codec", "Apache Commons Codec (shipped by Paper)", List.of(
                    new Artifact("commons-codec:commons-codec:1.16.0", "56595fb20b0b85bc91d0d503dad50bb7f1b9afc0eed5dffa6cbb25929000484d", C)),
                    List.of("org/apache/commons/codec/"), List.of()),
            // 바닐라가 서버 정보(기계 사양)를 볼 때 쓰는 OSHI 와 그 의존 JNA. 사양을 보여 주는 플러그인이 그대로 쓴다(AxGraves 2026-12-25 실측)
            new Group("jna", "Java Native Access (shipped by Paper)", List.of(
                    new Artifact("net.java.dev.jna:jna:5.15.0", "a564158d28ab5127fc6a958028ed54279fe0999662c46425b6a3b09a2a52094d", C),
                    new Artifact("net.java.dev.jna:jna-platform:5.15.0", "18b7f6e7d34ce89309a6d9052ae1a987e8e64057e2f683e01e50f2f2b59cd153", C)),
                    List.of("com/sun/jna/"), List.of()),
            new Group("oshi", "OSHI (system information, shipped by Paper)", List.of(
                    new Artifact("com.github.oshi:oshi-core:6.6.5", "ec2afad57aca1d362c3b313c258aa9f66b517a28c60162a70d5fab3ae1659288", C)),
                    List.of("oshi/hardware/", "oshi/software/", "oshi/util/"), List.of("jna")),
            // Paper 1.21.1 이 서버 jar 에 싣는 maven-artifact(버전 비교 ComparableVersion 등, Paper 라이브러리 로더가 쓴다)와 그 의존 plexus-utils.
            // FancyHolograms·FancyNpcs 가 업데이트 확인에 그대로 쓴다(2026-12-21 실측)
            // Paper 1.21.1 이 서버 jar 에 싣는 lz4-java(net.jpountz — XXHashFactory·LZ4Factory). 자기 해시·압축에 쓰는 플러그인이 그대로 쓴다(ItemsAdder 2026-12-21 실측)
            new Group("lz4-java", "LZ4 and xxHash (lz4-java, shipped by Paper)", List.of(
                    new Artifact("org.lz4:lz4-java:1.8.0", "d74a3334fb35195009b338a951f918203d6bbca3d1d359033dc33edd1cadc9ef", C)),
                    List.of("net/jpountz/"), List.of()),
            new Group("maven-artifact", "Apache Maven Artifact (version comparison, shipped by Paper)", List.of(
                    new Artifact("org.apache.maven:maven-artifact:3.9.6", "ad7a0fb408f8e47585ccc0d0011e0b501d93bfc9888d369bbd4a043d19475073", C),
                    new Artifact("org.codehaus.plexus:plexus-utils:3.5.1", "86e0255d4c879c61b4833ed7f13124e8bb679df47debb127326e7db7dd49a07b", C)),
                    List.of("org/apache/maven/artifact/"), List.of("commons-lang3")),
            // Paper 처럼 log4j-core 위에서: 플러그인이 루트 로거를 core Logger 로 바꿔 필터·어펜더를 단다(AuthMe·DiscordSRV 등). 호환 계층이 서버 로그 허브에 잇는다
            // (compat.log.Log4jServerBridge — 서버 로그가 log4j 루트의 필터·어펜더를 지나고, 플러그인 log4j 로그는 서버 콘솔·파일로).
            new Group("log4j", "Log4j (API, core and iostreams as shipped by Paper, joined to the server log)", List.of(
                    new Artifact("org.apache.logging.log4j:log4j-api:2.24.1", "6e77bb229fc8dcaf09038beeb5e9030b22e9e01b51b458b0183ce669ebcc92ef", C),
                    new Artifact("org.apache.logging.log4j:log4j-core:2.24.1", "00bcf388472ca80a687014181763b66d777177f22cbbf179fd60e1b1ac9bc9b0", C),
                    new Artifact("org.apache.logging.log4j:log4j-iostreams:2.24.1", "a0f5efdb33166aaaef12cd54f9b5ca940d7fa17575d770550f828f32702ef87e", C)),
                    List.of("org/apache/logging/log4j/"), List.of()),
            // Paper 1.21.3 이 서버 jar 에 싣는 JDBC 드라이버 둘(META-INF/libraries.list 의 sha256 그대로, N2b-6). 플러그인이 Class.forName("org.sqlite.JDBC") 처럼
            // 이름으로만 찾아도(FAWE 기록 DB) 점 표기 표지로 잡힌다.
            new Group("sqlite-jdbc", "SQLite JDBC driver (shipped by Paper)", List.of(
                    new Artifact("org.xerial:sqlite-jdbc:3.49.1.0", "5c8609d2ca341deb8c6f71778974b5ba4995c7d32d7c7c89d9392a3e72c39291", C)),
                    // 드라이버 이름 없이 주소만 쓰는 플러그인도 있다(DriverManager.getConnection("jdbc:sqlite:…"), SimpleLogin 2026-12-21) — 주소 앞머리도 표지
                    // 실행 중에 스스로 라이브러리를 받는 플러그인은 jar 에 좌표 이름만 있다(SayanVanish 의 StickyNote) — Paper 는 드라이버가 늘 있다
                    List.of("org/sqlite/", "jdbc:sqlite:", "sqlite-jdbc"), List.of()),
            new Group("mysql-connector-j", "MySQL JDBC driver (shipped by Paper)", List.of(
                    new Artifact("com.mysql:mysql-connector-j:9.2.0", "7e9941bbdcca244d878ea95bfff788fd9ba6a65af757f24be6c632930d61c7ed", C)),
                    List.of("com/mysql/cj/", "com/mysql/jdbc/", "jdbc:mysql:", "mysql-connector-j"), List.of()),
            new Group("brigadier", "Mojang Brigadier", List.of(
                    new Artifact("com.mojang:brigadier:1.3.10", "c8ee4136e474ac7723ca2b432ec8d1a2bc88ef7d1ec57c314ba9e33cdc83dd75", M)),
                    // Paper Brigadier 명령 API(Commands·CommandSourceStack·CustomArgumentType)만 보이는 플러그인도 Brigadier 트리를 만든다
                    List.of("com/mojang/brigadier/", org.domi.furnace.server.plugin.CompatPackages.paperBrigadierPackage()), List.of()),
            new Group("authlib", "Mojang authlib (GameProfile, Property)", List.of(
                    new Artifact("com.mojang:authlib:7.0.61", "09a152617bd23c86bf59db1f9ba82ede23ec8f691a824d6c5dec4f0175f82aa4", M)),
                    List.of("com/mojang/authlib/"), List.of("guava", "commons-io", "commons-lang3")),
            // 바닐라·Paper 가 싣는 com.mojang:logging(LogUtils.getLogger 등 — slf4j 위에 있다). Veinminer 가 그대로 쓴다(2026-12-21 실측)
            new Group("mojang-logging", "Mojang logging (LogUtils)", List.of(
                    new Artifact("com.mojang:logging:1.5.10", "de3031f2420d649b9a4152e4e160d50b87ce6e7b4d68163caf2b5ebbaf391f7e", M)),
                    List.of("com/mojang/logging/"), List.of()),
            new Group("datafixerupper", "Mojang DataFixerUpper (Codec, DynamicOps)", List.of(
                    new Artifact("com.mojang:datafixerupper:8.0.16", "ffc138bc2596c291781b0d5e211ccac51f0f2345f27fc2742f335cedf7e2870d", M)),
                    List.of("com/mojang/serialization/", "com/mojang/datafixers/"), List.of("guava", "fastutil")),
            // commons-logging API 는 Paper 처럼 jcl-over-slf4j 로(HttpClient 가 쓴다)
            new Group("httpclient", "Apache HttpClient (shipped by Paper)", List.of(
                    new Artifact("org.apache.httpcomponents:httpclient:4.5.14", "c8bc7e1c51a6d4ce72f40d2ebbabf1c4b68bfe76e732104b04381b493478e9d6", C),
                    new Artifact("org.apache.httpcomponents:httpcore:4.4.16", "6c9b3dd142a09dc468e23ad39aad6f75a0f2b85125104469f026e52a474e464f", C),
                    new Artifact("org.slf4j:jcl-over-slf4j:1.7.36", "ab57ca8fd223772c17365d121f59e94ecbf0ae59d08c03a3cb5b81071c019195", C)),
                    List.of("org/apache/http/", "org/apache/commons/logging/"), List.of("commons-codec")),
            // Paper 가 싣는 나머지(쓰는 플러그인은 드물지만 Paper 에서는 늘 보인다)
            new Group("protobuf", "Protocol Buffers (shipped by Paper)", List.of(
                    new Artifact("com.google.protobuf:protobuf-java:4.29.0", "16901851ebe5e89fe88aaad3c26866373695bc2e30627bb8932847e2f5fc2e76", C)),
                    List.of("com/google/protobuf/"), List.of()),
            // 로그 큐
            new Group("disruptor", "LMAX Disruptor (shipped by Paper)", List.of(
                    new Artifact("com.lmax:disruptor:3.4.4", "1524ed31f13bcabee1b6146e67be30c6317cb94fcd0c7c2f7c7a1f3e82087c51", C)),
                    List.of("com/lmax/disruptor/"), List.of()),
            // authlib 가 쓰는 JSON·Microsoft 로그인 라이브러리(1.21.3 Paper 가 싣는다)
            new Group("jackson", "Jackson (shipped by Paper)", List.of(
                    new Artifact("com.fasterxml.jackson.core:jackson-annotations:2.13.4", "ac5b27a634942391ca113850ee7db01df1499a240174021263501c05fc653b44", C),
                    new Artifact("com.fasterxml.jackson.core:jackson-core:2.13.4", "4c2e043200edd9ee7ba6fc378bd5c17784a5bf2388e152d208068b51fd0839cf", C),
                    new Artifact("com.fasterxml.jackson.core:jackson-databind:2.13.4.2", "ba1a368137f9b92f48dd07f299ff7a782a69487b853ef5578215426fcde8f08b", C)),
                    List.of("com/fasterxml/jackson/"), List.of()),
            // Microsoft 인증 라이브러리와 그 의존
            new Group("msal4j", "MSAL4J and Nimbus (shipped by Paper)", List.of(
                    new Artifact("com.microsoft.azure:msal4j:1.17.2", "797530d79d750700da2ecb70a27718d747e59c44ed3829a6d18f06c915721e1b", C),
                    new Artifact("com.nimbusds:oauth2-oidc-sdk:11.18", "e510e8c61c603584b7a541988bb7b2e3321c2d392e4943f5e77e396d994182bc", C),
                    new Artifact("com.nimbusds:nimbus-jose-jwt:9.40", "77128ed53756421bf59d2fc7f31554da29ea81cad8a5345977275adb7c5254c8", C),
                    new Artifact("com.nimbusds:content-type:2.3", "60349793e006fba96b532cb0c21e10e969fe0db8d87f91c3b9eaf82ba2998895", C),
                    new Artifact("com.nimbusds:lang-tag:1.7", "e8c1c594e2425bdbea2d860de55c69b69fc5d59454452449a0f0913c2a5b8a31", C),
                    new Artifact("net.minidev:json-smart:2.5.1", "86c0c189581b79b57b0719f443a724e9f628ffbb9eef645cf79194f5973a1001", C),
                    new Artifact("net.minidev:accessors-smart:2.5.1", "2796ae857d0c7be4bc3580daa4d3828d555212355f4c83d38dd0af0742b3c812", C),
                    new Artifact("com.github.stephenc.jcip:jcip-annotations:1.0-1", "4fccff8382aafc589962c4edb262f6aa595e34f1e11e61057d1c6a96e8fc7323", C)),
                    List.of("com/microsoft/aad/msal4j/", "com/nimbusds/", "net/minidev/", "net/jcip/"), List.of("jackson")),
            // 바닐라 1.21.3 의 프로파일러 훅
            new Group("jtracy", "Mojang jtracy (shipped by Paper)", List.of(
                    new Artifact("com.mojang:jtracy:1.0.36", "9c92b24db9be79f1c3631e0c39ab81d57c9dbb877e64bdffacd61a28f995afbc", M)),
                    List.of("com/mojang/jtracy/"), List.of()),
            // 주석·표준 인터페이스
            new Group("annotations", "Annotation libraries (shipped by Paper)", List.of(
                    new Artifact("com.google.code.findbugs:jsr305:3.0.2", "766ad2a0783f2687962c8ad74ceecc38a28b9f72a2d085ee438b7813e928d0c7", C),
                    new Artifact("com.google.j2objc:j2objc-annotations:3.0.0", "88241573467ddca44ffd4d74aa04c2bbfd11bf7c17e0c342c94c9de7a70a7c64", C),
                    new Artifact("com.google.j2objc:j2objc-annotations:3.0.0", "88241573467ddca44ffd4d74aa04c2bbfd11bf7c17e0c342c94c9de7a70a7c64", C),
                    new Artifact("org.checkerframework:checker-qual:3.43.0", "3fbc2e98f05854c3df16df9abaa955b91b15b3ecac33623208ed6424640ef0f6", C),
                    new Artifact("org.jspecify:jspecify:1.0.0", "1fad6e6be7557781e4d33729d49ae1cdc8fdda6fe477bb0cc68ce351eafdfbab", C),
                    new Artifact("javax.inject:javax.inject:1", "91c77044a50c481636c32d916fd89c9118a72195390452c81065080f957de7ff", C)),
                    List.of("javax/annotation/", "org/checkerframework/", "org/jspecify/", "javax/inject/"), List.of()),
            // JLine 터미널 구현(1.21.3 Paper 는 Jansi 대신 이것을 싣는다). jline-reader·terminal 은 서버 jar 에 있다
            new Group("jline-providers", "JLine terminal providers (shipped by Paper)", List.of(
                    new Artifact("org.jline:jline-terminal-ffm:3.27.1", "61b88b9d2ba22175ae5a69801da4d126eb0bdb4bb81538efa3d107c242c956f4", C),
                    new Artifact("org.jline:jline-terminal-jni:3.27.1", "e4bc64f1e68e9fb25d80517338e76abca1e0145b82e389b5c2b2c7d71d150f82", C),
                    new Artifact("org.jline:jline-native:3.27.1", "636646da40413e74963b3f4b40c9c5dcfb42f3d0ecf1b93d6ddf5c895effe422", C)),
                    List.of("org/jline/terminal/impl/ffm/", "org/jline/terminal/impl/jni/", "org/jline/nativ/"), List.of()),
            // 명령줄 인자
            new Group("jopt-simple", "JOpt Simple (shipped by Paper)", List.of(
                    new Artifact("net.sf.jopt-simple:jopt-simple:6.0-alpha-3", "d440ceb839d6adb5cfa81aa321813d60255e68a3e9ca564c91126599310abde5", C)),
                    List.of("joptsimple/"), List.of()),
            // 콘솔 어펜더
            new Group("terminalconsoleappender", "TerminalConsoleAppender (shipped by Paper)", List.of(
                    new Artifact("net.minecrell:terminalconsoleappender:1.3.0", "1afea1bca095068f7f4483f061feed94753be34233ddb0df9ec380fc14d5a985", C)),
                    List.of("net/minecrell/terminalconsole/"), List.of("log4j")),
            // Paper 플러그인 로더의 MavenLibraryResolver 가 받는 타입(호환 계층의 서명에 있다)과 Paper 가 싣는 해석기 전체
            new Group("maven-resolver", "Apache Maven Resolver (shipped by Paper)", List.of(
                    new Artifact("org.apache.maven.resolver:maven-resolver-api:1.9.18", "ebfb9e1dfeea3c2017905184581e007874b4eaac9d28bfffcfe5133d70ac6339", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-spi:1.9.18", "d364fce9a17b0e0b073c26efa92af95b29c00c42943dced4a1168a7923fd3fe1", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-util:1.9.18", "2eb0ea667bc489384478231dda7516407d4b5b22a138077229871de9362a7ae2", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-impl:1.9.18", "6bb9c90d007098004749c867da2eaf5785fc1139907718749c1097bdb2929bf8", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-named-locks:1.9.18", "098de7bbc5b0b26c3eff74ac30ffba6680fdab9bf4aebab95c3f5e2fe9eaeea8", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-connector-basic:1.9.18", "f88d97d0f18571a675e73b45d6a9384b00322c9fae514ad6761d65b729a4e82a", C),
                    new Artifact("org.apache.maven.resolver:maven-resolver-transport-http:1.9.18", "1fa02272da7a604718f22e2bc9775f14350487548ffc30a2ffaae1c2d1d1a58a", C),
                    new Artifact("org.apache.maven:maven-resolver-provider:3.9.6", "73b00b244b7b9e285654a45e765892bf5d369da77d42b5b4b5429122ed198a33", C),
                    new Artifact("org.apache.maven:maven-model:3.9.6", "4f8f07fdb6b8701fa89a23a2edf830808fd65892d90cce40c0e6df7c8f2fcb62", C),
                    new Artifact("org.apache.maven:maven-model-builder:3.9.6", "5f96dafbc411ee4b1e8426368d0d31d05ab5a4dace69808143142a0017598721", C),
                    new Artifact("org.apache.maven:maven-builder-support:3.9.6", "e1f4d2784459ce8a34b9dae1829a1999b569e483e21ee9faa7368691e729296e", C),
                    new Artifact("org.apache.maven:maven-repository-metadata:3.9.6", "e047a67b204c434994253e2ab5bdff5fe8cb7ada9316ac3e754c39f900ea847b", C),
                    new Artifact("org.codehaus.plexus:plexus-interpolation:1.26", "b3b5412ce17889103ea564bcdfcf9fb3dfa540344ffeac6b538a73c9d7182662", C),
                    new Artifact("org.eclipse.sisu:org.eclipse.sisu.inject:0.9.0.M2", "9b62bcfc352a2ec87da8b01e37c952a54d358bbb1af3f212648aeafe7ab2dbb5", C)),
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
