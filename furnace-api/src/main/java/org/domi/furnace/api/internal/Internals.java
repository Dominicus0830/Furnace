// 서버 내부 객체("NMS")에 닿는 공식 다리다. Furnace 내부 코드는 난독화되지 않은 평범한 자바다.
// 그래서 furnace-server 를 compileOnly 로 받고 이 다리로 객체를 꺼내 쓰면, 리플렉션이나 매핑 없이 바로 부를 수 있다(docs/api/internals.md).
//
// 보장하는 것은 다음과 같다.
//   이 인터페이스 자체(버전 중립)
//   소유 스레드 규칙(꺼낸 객체는 그 객체를 가진 region 스레드에서만 건네준다)
//   친절한 오류
//
// 보장하지 않는 것은 내부 클래스와 메서드의 이름·동작이다. 마인크래프트 버전이나 Furnace 버전이 바뀌면 달라질 수 있다.
// 그래서 다음과 같이 쓴다.
//   (1) 먼저 안정 API(엔티티·블록 엔티티 NBT, 이벤트, 스케줄러)로 되는지 본다.
//   (2) 내부 접근은 플러그인 안 한 곳에 모은다.
//   (3) onEnable 첫 줄에 requireMinecraft("1.21.1") 로 지원 버전을 밝힌다.
// 안정 API 로 올려야 할 쓰임새는 이슈로 알려 달라.
package org.domi.furnace.api.internal;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

public interface Internals {

    /** 실행 중인 서버의 다리. {@code Furnace.server().internals()} 와 같다. 처음 부른 플러그인 이름을 서버 로그에 한 번 남긴다. */
    static Internals get() { return Furnace.server().internals(); }

    // ------------------------------------------------------------------ 버전

    /** "1.21.1". */
    String minecraftVersion();

    /** 프로토콜 번호(1.21.1 = 767). */
    int protocolVersion();

    /** 저장 데이터 버전(1.21.1 = 3955). NBT 키 구조가 이 버전을 따른다. */
    int dataVersion();

    /** 지금 마인크래프트 버전이 versions 중 하나인가. */
    default boolean isMinecraft(String... versions) {
        String v = minecraftVersion();
        for (String s : versions) if (v.equals(s)) return true;
        return false;
    }

    /**
     * 지금 마인크래프트 버전이 versions 중 하나가 아니면 {@link UnsupportedVersionException} 을 던진다.
     * 내부 접근을 쓰는 플러그인이 onEnable 첫 줄에서 부르면, 맞지 않는 서버에서 엉뚱한 NoSuchMethodError 가 나는 대신 이유가 분명한 오류로 켜지지 않는다.
     */
    default void requireMinecraft(String... versions) {
        if (!isMinecraft(versions)) throw new UnsupportedVersionException(minecraftVersion(), versions);
    }

    // ------------------------------------------------------------------ 호환 어댑터 설정

    /**
     * <b>호환 어댑터 전용</b>(Bukkit·Paper 어댑터가 서버 설정을 받는 통로, 예전 {@code Furnace#compatOption}). 플러그인은 기대면 안 된다. 예고 없이 바뀐다.
     * 서버가 어댑터에게 넘기기로 한 {@code plugins.compat.*} 키의 값만 준다(예: {@code plugins.compat.scheduler.async-threads}·{@code plugins.compat.config.paper-default-separator}, 소문자로 다듬은 값).
     * 안 적었거나 기본값과 같게 적었거나 다른 키면 null(= 어댑터의 기본값).
     */
    default String compatOption(String key) { return null; }

    /** <b>호환 어댑터 전용</b>: 서버 작업 디렉터리(ops.json·server.properties 가 있는 곳 — Paper 의 현재 디렉터리 자리). */
    default java.nio.file.Path serverDirectory() { return java.nio.file.Path.of(""); }

    /**
     * <b>호환 어댑터 전용</b>: 서버 자동 저장 주기(틱, 설정 {@code autosave-ticks}). Paper 월드 설정의 {@code chunks.auto-save-interval} 기본값이
     * 서버 자동 저장 주기를 따르는 것을 옮길 때 쓴다(불안정).
     */
    default int autosavePeriodTicks() { return 6000; }

    /** <b>호환 어댑터 전용</b>: 다음 자동 저장까지 남은 서버 틱(바닐라 {@code MinecraftServer.ticksUntilAutosave}). 불안정. */
    default int ticksUntilAutosave() { return autosavePeriodTicks(); }

    /** <b>호환 어댑터 전용</b>: 서버 틱 속도(바닐라 {@code ServerTickRateManager.tickrate}, 기본 20). 불안정. */
    default float tickRate() { return 20.0f; }

    /** <b>호환 어댑터 전용</b>: 틱 속도를 바꾸고 접속자에게 알린다(바닐라 {@code setTickRate}). 불안정. */
    default void setTickRate(float rate) { throw new UnsupportedOperationException("setTickRate"); }

    /** <b>호환 어댑터 전용</b>: 서버 틱이 정지(/tick freeze) 중인가. 불안정. */
    default boolean tickFrozen() { return false; }

    /** <b>호환 어댑터 전용</b>: 정지·해제(바닐라 {@code setFrozen}: 정지 전에 sprint 를 멈춘다). 불안정. */
    default void setTickFrozen(boolean frozen) { throw new UnsupportedOperationException("setTickFrozen"); }

    /** <b>호환 어댑터 전용</b>: 정지 중 남은 step 수(바닐라 {@code frozenTicksToRun}). 불안정. */
    default int tickStepsLeft() { return 0; }

    /** <b>호환 어댑터 전용</b>: 정지 중이면 n 틱 진행을 요청하고 참(바닐라 {@code stepGameIfPaused}). 불안정. */
    default boolean stepTicks(int ticks) { return false; }

    /** <b>호환 어댑터 전용</b>: 진행 중이던 step 을 멈춘다(있었으면 참). 불안정. */
    default boolean stopStepping() { return false; }

    /** <b>호환 어댑터 전용</b>: sprint 중인가. 불안정. */
    default boolean tickSprinting() { return false; }

    /** <b>호환 어댑터 전용</b>: n 틱 sprint 를 요청한다(이미 sprint 중이었으면 참, 바닐라 {@code requestGameToSprint}). 불안정. */
    default boolean requestTickSprint(int ticks) { return false; }

    /** <b>호환 어댑터 전용</b>: sprint 를 끝내고 보고한다(sprint 중이었으면 참). 불안정. */
    default boolean stopTickSprint() { return false; }

    /** <b>호환 어댑터 전용</b>: 저장이 돌거나 기다리는 중인가(바닐라 {@code MinecraftServer.isSaving}). 불안정. */
    default boolean isSaving() { return false; }

    /** <b>호환 어댑터 전용</b>: 명령 저장소(/data storage, 바닐라 {@code CommandStorage#get}) 한 칸의 사본 — 없으면 빈 compound. 아무 스레드. 불안정. */
    default org.domi.furnace.api.nbt.NbtCompound commandStorageGet(String id) { throw new UnsupportedOperationException("commandStorageGet"); }

    /** <b>호환 어댑터 전용</b>: 명령 저장소 한 칸을 바꾼다(빈 compound 면 지운다 — 바닐라 {@code CommandStorage#set}). 아무 스레드. 불안정. */
    default void commandStorageSet(String id, org.domi.furnace.api.nbt.NbtCompound tag) { throw new UnsupportedOperationException("commandStorageSet"); }

    /** <b>호환 어댑터 전용</b>: 명령 저장소에 든 모든 id(바닐라 {@code CommandStorage#keys}). 아무 스레드. 불안정. */
    default java.util.List<String> commandStorageKeys() { throw new UnsupportedOperationException("commandStorageKeys"); }

    /** <b>호환 어댑터 전용</b>: 서버 틱을 도는 스레드(바닐라 {@code MinecraftServer.serverThread} — Furnace 는 전역 틱 스레드). 불안정. */
    default Thread serverThread() { return null; }

    /** <b>호환 어댑터 전용</b>: 마지막 서버 틱이 시작한 시각(nanoTime, Paper {@code MinecraftServer.lastTick}). 아직 없으면 0. 불안정. */
    default long lastTickStartNanos() { return 0L; }

    /** <b>호환 어댑터 전용</b>: 다음 서버 틱 마감(nanoTime, 바닐라 {@code MinecraftServer.nextTickTimeNanos}). 박동이 없으면 0. 불안정. */
    default long nextTickNanos() { return 0L; }

    /** <b>호환 어댑터 전용</b>: 오래 걸리는 일이 이 시각(nanoTime)까지 나아갔다 — 감시자(max-tick-time)가 멈춘 시간을 그 뒤부터 센다. 아무 스레드. 불안정. */
    default void tickProgress(long nanos) {}

    /** 멈춘 틱 감시의 한도(ms)를 바꾼다. 0 이하면 감시를 끝낸다. 운영자가 감시를 꺼 두었으면(max-tick-time) 아무것도 켜지 않는다. */
    default void watchdogLimit(long millis) { throw new UnsupportedOperationException("watchdogLimit"); }

    /**
     * <b>호환 어댑터 전용</b>: server.properties 와 서버 실행 값(Paper CraftServer 의 설정 조회 자리). 부를 때마다 지금 값을 뜬다. 불안정.
     */
    /**
     * 서버 자원 팩 바꾸기(Paper 의 {@code DedicatedServerProperties.serverResourcePackInfo} 를 플러그인이 바꾸는 길 — 이후 접속자에게 이 팩을 보낸다).
     * url 이 비어 있으면 서버 팩을 없앤다. prompt 는 JSON 글(없으면 null).
     */
    default void setServerResourcePack(java.util.UUID id, String url, String hash, boolean required, String promptJson) {
        throw new UnsupportedOperationException("setServerResourcePack");
    }

    default ServerSettings serverSettings() { throw new UnsupportedOperationException("serverSettings"); }

    /**
     * <b>호환 어댑터 전용</b>: 지금 server.properties 값 전부(바닐라 {@code Settings#cloneProperties} 꼴, 읽기만 할 것). 값이 바뀌기 전까지는
     * 같은 객체를 돌려주므로 호출하는 쪽은 객체가 바뀌었는지로 변경을 안다. 불안정.
     */
    default java.util.Properties serverProperties() { throw new UnsupportedOperationException("serverProperties"); }

    /** <b>호환 어댑터 전용</b>: 플레이어 잠수 시간(분, 0 = 끔) — /setidletimeout 과 같이 server.properties 에 쓴다. */
    default void setIdleTimeout(int minutes) { throw new UnsupportedOperationException("setIdleTimeout"); }

    /** <b>호환 어댑터 전용</b>: 날기 허용(allow-flight)을 지금부터 바꾼다. server.properties 는 그대로이고, /reload 하면 파일 값으로 돌아간다(Paper 와 같음). */
    default void setAllowFlight(boolean value) { throw new UnsupportedOperationException("setAllowFlight"); }

    /** <b>호환 어댑터 전용</b>: 서버의 PVP 값(바닐라 {@code MinecraftServer#isPvpAllowed}). 월드의 PVP 는 월드마다 따로라 이 값을 바꿔도 그대로다. */
    default boolean pvpSetting() { throw new UnsupportedOperationException("pvpSetting"); }

    /** server.properties 는 그대로이고, /reload 하면 파일 값으로 돌아간다. */
    default void setPvpSetting(boolean value) { throw new UnsupportedOperationException("setPvpSetting"); }

    /** <b>호환 어댑터 전용</b>: 정품 확인(online-mode)을 바꾼다. 바꾼 뒤 시작하는 로그인부터 쓰이고 server.properties 는 그대로다. */
    default void setOnlineMode(boolean value) { throw new UnsupportedOperationException("setOnlineMode"); }

    /** <b>호환 어댑터 전용</b>: 정품 확인 때 접속 주소도 견주는가(prevent-proxy-connections, 지금 값). */
    default boolean preventProxyConnections() { throw new UnsupportedOperationException("preventProxyConnections"); }

    default void setPreventProxyConnections(boolean value) { throw new UnsupportedOperationException("setPreventProxyConnections"); }

    /** <b>호환 어댑터 전용</b>: 로그인 암호화에 쓰는 서버 열쇠 쌍(바닐라 {@code MinecraftServer#getKeyPair}). */
    default java.security.KeyPair loginKeyPair() { throw new UnsupportedOperationException("loginKeyPair"); }

    /** 새 열쇠 쌍은 바꾼 뒤 시작하는 로그인부터 쓰인다. */
    default void setLoginKeyPair(java.security.KeyPair keys) { throw new UnsupportedOperationException("setLoginKeyPair"); }

    /**
     * <b>호환 어댑터 전용</b>: 접속 가능 인원을 지금부터 바꾼다(Bukkit setMaxPlayers — 바닐라·Paper 처럼 server.properties 는 그대로, 재시작하면 원래 값).
     * 이미 접속한 사람은 내보내지 않는다. 상태 응답·접속 거절 판정·/list 가 새 값을 쓴다. 0 이하여도 받는다(Paper 와 같음).
     */
    default void setMaxPlayers(int max) { throw new UnsupportedOperationException("setMaxPlayers"); }

    /** 호환 어댑터 전용: 빈 서버 일시정지까지의 초(0 이하 = 멈추지 않음, Paper getPauseWhenEmptyTime). */
    default int pauseWhenEmptySeconds() { throw new UnsupportedOperationException("pauseWhenEmptySeconds"); }

    default void setPauseWhenEmptySeconds(int seconds) { throw new UnsupportedOperationException("setPauseWhenEmptySeconds"); }

    /** 호환 어댑터 전용: 비어서 게임 틱이 멈춰 있는가. */
    default boolean paused() { throw new UnsupportedOperationException("paused"); }

    /** 호환 어댑터 전용: allow 가 거짓이면 name 때문에 멈추지 않는다(alive 가 거짓이 되면 잊는다). */
    default void allowPausing(String name, java.util.function.BooleanSupplier alive, boolean allow) {
        throw new UnsupportedOperationException("allowPausing");
    }

    /** <b>호환 어댑터 전용</b>: MOTD 원문(motd-format 에 따라 해석되기 전의 문자열, 지금 값). */
    default String motdRaw() { throw new UnsupportedOperationException("motdRaw"); }

    /** <b>호환 어댑터 전용</b>: MOTD 를 지금부터 바꾼다(Bukkit setMotd — server.properties 는 그대로). 원문은 motd-format 에 따라 해석된다. */
    default void setMotd(String raw) { throw new UnsupportedOperationException("setMotd"); }

    /**
     * <b>호환 어댑터 전용</b>: 목록 파일(이름 {@code ops}·{@code banned-players}·{@code banned-ips}·{@code whitelist})의 항목 — 키(바닐라
     * {@code getKeyForUser}: UUID 문자열·IP) → 항목 JSON(바닐라 {@code serialize}) 사본, 서버 목록의 지도 순서. 만료 항목도 그대로. 불안정.
     */
    default java.util.Map<String, String> storedUserEntries(String list) { throw new UnsupportedOperationException("storedUserEntries"); }

    /** <b>호환 어댑터 전용</b>: 그 키의 항목 JSON, 없으면 null. */
    default String storedUserEntry(String list, String key) { throw new UnsupportedOperationException("storedUserEntry"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code StoredUserList#add} — 넣고 파일에 쓴다. 같은 JSON 이 이미 있으면 그대로 둔다. */
    default void putStoredUserEntry(String list, String key, String json) { throw new UnsupportedOperationException("putStoredUserEntry"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code StoredUserList#remove} — 빼고 파일에 쓴다. */
    default void removeStoredUserEntry(String list, String key) { throw new UnsupportedOperationException("removeStoredUserEntry"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code StoredUserList#load} — 파일에서 다시 읽는다(파일이 없으면 그대로). */
    default void reloadStoredUserList(String list) throws java.io.IOException { throw new UnsupportedOperationException("reloadStoredUserList"); }

    /**
     * <b>호환 어댑터 전용</b>: 지금 그 엔티티를 추적하는(바닐라 {@code TrackedEntity.seenBy}) 플레이어의 UUID — 자기 자신은 빠진다. 사본, 아무 스레드.
     */
    default java.util.List<java.util.UUID> trackingPlayers(org.domi.furnace.api.entity.Entity entity) { throw new UnsupportedOperationException("trackingPlayers"); }

    /**
     * <b>호환 어댑터 전용</b>: 그 접속이 끝나 접속자 목록에서 빠진 뒤(퇴장 이벤트·저장 다음, 로그인 거부도) 한 번 부른다. 이미 끝났으면 그 자리에서 부른다.
     * 접속마다 만든 것을 놓는 자리다 — 부르는 스레드는 정해지지 않았으니 짧게 끝낸다. 서버의 플레이어가 아니면 아무것도 하지 않는다.
     */
    default void whenGone(org.domi.furnace.api.entity.Player player, Runnable task) { }

    /** <b>호환 어댑터 전용</b>: 그 월드를 목록에서 뗀 뒤(내리기 이벤트 다음) 한 번 부른다. 이미 뗐으면 그 자리에서. 규칙은 {@link #whenGone} 과 같다. */
    default void whenUnloaded(org.domi.furnace.api.world.World world, Runnable task) { }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code GameProfileCache#add} — 사용자 캐시(usercache.json)에 넣고(만료 한 달 뒤) 저장한다. 아무 스레드. */
    default void profileCacheAdd(org.domi.furnace.api.entity.ProfileData profile) { throw new UnsupportedOperationException("profileCacheAdd"); }

    /** <b>호환 어댑터 전용</b>: Paper {@code GameProfileCache#getProfileIfCached} — 캐시에 있으면(만료는 보지 않음) 접근 순서를 올리고 돌려준다. 조회·생성 없음. */
    default java.util.Optional<org.domi.furnace.api.entity.ProfileData> profileCacheTouch(String name) { throw new UnsupportedOperationException("profileCacheTouch"); }

    /**
     * <b>호환 어댑터 전용</b>: Paper {@code GameProfileCache#get(String)} — 캐시(만료 확인), 없으면 서버 조회기, 그래도 없으면 오프라인 모드에서
     * 받은 이름 그대로의 오프라인 프로필을 만들어 넣는다(Paper 는 원래 이름, 바닐라는 소문자). Mojang 에 묻지는 않는다.
     */
    default java.util.Optional<org.domi.furnace.api.entity.ProfileData> profileCacheGet(String name) { throw new UnsupportedOperationException("profileCacheGet"); }

    /**
     * <b>호환 어댑터 전용</b>: authlib {@code MinecraftSessionService#hasJoinedServer} — 세션 서버에 그 이름이 이 서버 id 로 접속했는지 묻는다(블로킹).
     * 세션이 없으면 null. 인증 서버에 닿지 못하면 IOException. 불안정.
     */
    default org.domi.furnace.api.entity.ProfileData sessionHasJoined(String name, String serverId, java.net.InetAddress ip) throws java.io.IOException {
        throw new UnsupportedOperationException("sessionHasJoined");
    }

    /**
     * <b>호환 어댑터 전용</b>: authlib {@code MinecraftSessionService#joinServer} — 세션 서버에 접속을 알린다(블로킹). 성공이면 null, 거절이면 세션 서버의
     * 오류 글. 인증 서버에 닿지 못하면 IOException. 불안정.
     */
    default String sessionJoin(java.util.UUID profileId, String accessToken, String serverId) throws java.io.IOException {
        throw new UnsupportedOperationException("sessionJoin");
    }

    /** <b>호환 어댑터 전용</b>: authlib {@code fetchProfile(id, requireSecure)} — 세션 서버의 프로필(블로킹, 캐시에 넣지 않는다). 없거나 실패면 null. 불안정. */
    default org.domi.furnace.api.entity.ProfileData sessionFetchProfile(java.util.UUID id, boolean signed) { throw new UnsupportedOperationException("sessionFetchProfile"); }

    /** <b>호환 어댑터 전용</b>: authlib {@code GameProfileRepository} 의 이름 조회 하나(서비스 서버, 블로킹, 캐시 없음). 없거나 실패면 null. 불안정. */
    default org.domi.furnace.api.entity.ProfileData lookupProfileByName(String name) { throw new UnsupportedOperationException("lookupProfileByName"); }

    /** <b>호환 어댑터 전용</b>: 서버가 받은 Mojang 공개키 — {@code profileKeys} 면 플레이어 인증서 키, 아니면 프로필 속성 키(아직 못 받았으면 빈 목록). 불안정. */
    default java.util.List<java.security.PublicKey> servicesPublicKeys(boolean profileKeys) { return java.util.List.of(); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code GameProfileCache#save} — usercache.json 에 쓴다. */
    default void profileCacheSave() { throw new UnsupportedOperationException("profileCacheSave"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code MinecraftServer#isTimeProfilerRunning} — /debug start 가 요청됐거나 진행 중인가. */
    default boolean timeProfilerRunning() { return false; }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code MinecraftServer#isRecordingMetrics} — /perf start 기록이 진행 중인가. */
    default boolean recordingMetrics() { return false; }

    /** /debug start 와 같은 상태: 다음 서버 틱 머리에서 틱 프로파일을 시작한다. */
    default void startTimeProfiler() { throw new UnsupportedOperationException("startTimeProfiler"); }

    /** /debug stop 과 같은 상태: {걸린 nanos, 틱 수}. 돌고 있지 않았으면 null. */
    default long[] stopTimeProfiler() { throw new UnsupportedOperationException("stopTimeProfiler"); }

    /** /perf 와 같은 기록기로 새로 시작한다(하던 기록은 버린다). stopped 는 {초, 틱 수}, report 는 보고서 압축 파일. 둘 다 서버 틱 스레드에서. */
    default void startRecordingMetrics(java.util.function.Consumer<double[]> stopped, java.util.function.Consumer<java.nio.file.Path> report) {
        throw new UnsupportedOperationException("startRecordingMetrics");
    }

    default void stopRecordingMetrics() { throw new UnsupportedOperationException("stopRecordingMetrics"); }

    default void finishRecordingMetrics() { throw new UnsupportedOperationException("finishRecordingMetrics"); }

    default void cancelRecordingMetrics() { throw new UnsupportedOperationException("cancelRecordingMetrics"); }

    /** 지금 데이터 팩의 태그를 접속자에게 다시 보낸다. */
    default void broadcastTags() { throw new UnsupportedOperationException("broadcastTags"); }

    /** 그 자리에서 자연 생성 한 번(상한 셈 없음, 종류는 MobCategory 이름). 자리의 지역 스레드에서 돈다. */
    default void spawnCategoryAt(org.domi.furnace.api.world.World world, String category, org.domi.furnace.api.world.BlockPos pos) {
        throw new UnsupportedOperationException("spawnCategoryAt");
    }

    /**
     * <b>호환 어댑터 전용</b>: /perf 기록 중이면 플러그인 프로파일러 구간을 연다(바닐라 {@code ProfilerFiller#push} — Paper 는 기록 중 getProfiler 가
     * 활성 프로파일러다). 기록 중이 아니면 아무것도 안 한다. 아무 스레드(스레드마다 경로를 따로 쌓는다).
     */
    default void perfPush(String name) {}

    /** <b>호환 어댑터 전용</b>: {@link #perfPush} 로 연 구간을 닫는다. */
    default void perfPop() {}

    /** <b>호환 어댑터 전용</b>: /perf 기록 중이면 지금 구간에 센 값을 더한다(바닐라 {@code ProfilerFiller#incrementCounter}). */
    default void perfCount(String name, int amount) {}

    /** {@link #trackerEdit} 의 op: 그 관찰자에 대해 보임을 지금 다시 정한다(바닐라 {@code TrackedEntity.updatePlayer}). */
    int TRACKER_UPDATE = 0;
    /** {@link #trackerEdit} 의 op: 그 관찰자를 보는 사람에서 빼고 지운다(바닐라 {@code TrackedEntity.removePlayer}). */
    int TRACKER_REMOVE = 1;
    /** {@link #trackerEdit} 의 op: 보는 사람 모두에게 지우되 보는 사람 목록은 둔다(바닐라 {@code TrackedEntity.broadcastRemoved}, viewer 는 null). */
    int TRACKER_REMOVED_ALL = 2;
    /** {@link #trackerEdit} 의 op: 그 관찰자에게 스폰 묶음을 보낸다 — 보는 사람 목록은 그대로(바닐라 {@code ServerEntity.addPairing}). */
    int TRACKER_ADD_PAIRING = 3;
    /** {@link #trackerEdit} 의 op: 그 관찰자에게 지운다 — 보는 사람 목록은 그대로(바닐라 {@code ServerEntity.removePairing}). */
    int TRACKER_REMOVE_PAIRING = 4;
    /** {@link #trackerEdit} 의 op: 바뀐 위치·회전·데이터를 지금 보는 사람에게 보낸다(바닐라 {@code ServerEntity.sendChanges}, viewer 는 null). */
    int TRACKER_SEND_CHANGES = 5;

    /**
     * <b>호환 어댑터 전용</b>: 그 엔티티의 스폰 묶음(바닐라 {@code ServerEntity.sendPairingData}). 몹·물건은 그 엔티티를 가진 스레드, 플레이어는
     * 그 플레이어를 가진 스레드에서. 추적하지 않는 엔티티면 빈 목록.
     */
    default java.util.List<org.domi.furnace.api.packet.ClientboundPacket> trackerPairing(org.domi.furnace.api.entity.Entity target) {
        throw new UnsupportedOperationException("trackerPairing");
    }

    /**
     * <b>호환 어댑터 전용</b>: 마지막으로 보는 사람에게 보낸 값 {x, y, z, 속도 x, y, z, 몸 yaw, pitch, 머리 yaw}(도 단위 — 바닐라
     * {@code ServerEntity.getPositionBase·getLastSentMovement·getLastSent*Rot}). 추적하지 않으면 null. 호출 스레드는 {@link #trackerPairing} 과 같다.
     */
    default double[] trackerSentState(org.domi.furnace.api.entity.Entity target) { throw new UnsupportedOperationException("trackerSentState"); }

    /**
     * <b>호환 어댑터 전용</b>: 서버 엔티티 추적기를 고친다(op 는 {@code TRACKER_*}). 몹·물건은 그 엔티티를 가진 스레드에서 불러야 한다.
     * 플레이어 대상은 관찰자 쪽 region 이 추적하므로 아무 스레드(지우기는 관찰자 주인 스레드로 넘긴다).
     */
    default void trackerEdit(org.domi.furnace.api.entity.Entity target, org.domi.furnace.api.entity.Player viewer, int op) {
        throw new UnsupportedOperationException("trackerEdit");
    }

    /**
     * <b>호환 어댑터 전용</b>: 그 월드의 잠 상태(바닐라 {@code ServerLevel.sleepStatus}) — {활동 중인 접속자 수, 자는 사람 수}(같은 순간의 사본).
     * 서버 잠 상태는 동기화돼 있어 아무 스레드.
     */
    default int[] sleepCounts(org.domi.furnace.api.world.World world) { throw new UnsupportedOperationException("sleepCounts"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code SleepStatus#update(players)} — 그 월드에 있는 그 플레이어들로 다시 센다. 수가 바뀌어 알릴 일이면 참. 아무 스레드. */
    default boolean sleepUpdate(org.domi.furnace.api.world.World world, java.util.List<java.util.UUID> players) { throw new UnsupportedOperationException("sleepUpdate"); }

    /** <b>호환 어댑터 전용</b>: Paper {@code SleepStatus#areEnoughDeepSleeping(percentage, players)} — 그 월드에 있는 그 플레이어들로 본다. 아무 스레드. */
    default boolean sleepEnoughDeep(org.domi.furnace.api.world.World world, int percentage, java.util.List<java.util.UUID> players) {
        throw new UnsupportedOperationException("sleepEnoughDeep");
    }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code SleepStatus#removeAllSleepers} — 자는 사람 수만 0 으로(플레이어는 깨우지 않는다). 아무 스레드. */
    default void sleepRemoveAll(org.domi.furnace.api.world.World world) { throw new UnsupportedOperationException("sleepRemoveAll"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code ServerLevel#updateSleepingPlayerList} — 다시 세어 바뀌었으면 그 차원에 알린다(서버 잠자기와 같은 길). 아무 스레드. */
    default void updateSleepingPlayerList(org.domi.furnace.api.world.World world) { throw new UnsupportedOperationException("updateSleepingPlayerList"); }

    /**
     * 접속한 플레이어의 게임 모드 바꾸기(NMS {@code ServerPlayerGameMode#changeGameModeForPlayer}, whole 이면 {@code ServerPlayer#setGameMode} 전부).
     * 이벤트를 거친다. 아무 스레드. 돌려줌: 바꿨으면 true, 취소됐으면 false, 이미 그 모드면 null.
     */
    default Boolean changeGameMode(org.domi.furnace.api.entity.Player player, org.domi.furnace.api.entity.GameMode mode,
                                   org.domi.furnace.api.event.player.PlayerGameModeChangeEvent.Cause cause, boolean whole) {
        throw new UnsupportedOperationException("changeGameMode");
    }

    /**
     * <b>호환 어댑터 전용</b>: 그 플레이어의 지금 서명 채팅 세션(바닐라 {@code ServerPlayer.chatSession} — 클라이언트가 보내 서버가 검증한 것). 없으면 null.
     * 세션은 채팅 사슬(전역 스레드)에서 바뀌고 읽기는 아무 스레드.
     */
    default ChatSession chatSession(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("chatSession"); }

    /** {@link #chatSession} 의 값: 세션 번호와 공개 키(만료 시각, X.509 RSA 키, Mojang 키 서명 — 사본). */
    record ChatSession(java.util.UUID sessionId, java.time.Instant expiresAt, java.security.PublicKey key, byte[] keySignature) {}

    /**
     * <b>호환 어댑터 전용</b>: 그 플레이어 연결의 keep-alive 상태(바닐라·Paper {@code ServerCommonPacketListenerImpl} 의 keepAliveTime·keepAlivePending·keepAliveChallenge).
     * 서버가 보내기·시간 초과 판정에 쓰는 값 그 자체라, 바꾸면 다음 판정에 든다. 접속이 없으면 null. 아무 스레드.
     */
    default KeepAlive keepAlive(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("keepAlive"); }

    /** {@link #keepAlive} 의 값. 시각은 바닐라 {@code Util.getMillis} 와 같은 단조 밀리초, 도전값은 보낸 시각과 같은 수. */
    interface KeepAlive {
        long time();
        void time(long millis);
        boolean pending();
        void pending(boolean value);
        long challenge();
        void challenge(long value);
        /** 닫는 중인가(Paper closed)와 그 시각(closedListenerTime). */
        boolean closed();
        void closed(boolean value);
        long closedTime();
        void closedTime(long millis);
    }

    /** 그 연결이 순간이동 확인을 기다리는 중인가. */
    default boolean awaitingTeleport(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("awaitingTeleport"); }

    /** 마지막으로 {@code PlayerMoveEvent} 를 견준 자리 {x, y, z, yaw, pitch}. 아직 없으면 null. */
    default double[] moveEventBase(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("moveEventBase"); }

    /** 바닐라·Paper {@code checkLimit}: 그 시각의 사용 요청을 받아도 되는가. 서버 연결이 없으면 참. */
    default boolean allowUse(org.domi.furnace.api.entity.Player player, long millis) { throw new UnsupportedOperationException("allowUse"); }

    /** <b>호환 어댑터 전용</b>: 플레이어 지연(밀리초)을 바로 정한다(바닐라 접속 처리기 latency 칸 쓰기 — 탭 목록 지연 갱신이 이 값을 보낸다). */
    default void setLatency(org.domi.furnace.api.entity.Player player, int millis) { throw new UnsupportedOperationException("setLatency"); }

    /** <b>호환 어댑터 전용</b>: server.properties 의 white-list 만 저장한다(바닐라 {@code DedicatedServer#storeUsingWhiteList} — 지금 켜짐 여부는 그대로). */
    default void storeWhiteList(boolean value) { throw new UnsupportedOperationException("storeWhiteList"); }

    /** <b>호환 어댑터 전용</b>: enforce-whitelist 를 지금부터 바꾼다(Bukkit setWhitelistEnforced — server.properties 는 그대로). */
    default void setWhitelistEnforced(boolean value) { throw new UnsupportedOperationException("setWhitelistEnforced"); }

    /** <b>호환 어댑터 전용</b>: 서버 아이콘(server-icon.png)을 PNG 바이트로. 없으면 null. */
    default byte[] serverIconPng() { throw new UnsupportedOperationException("serverIconPng"); }

    /** <b>호환 어댑터 전용</b>: 기본 게임 모드("survival"·"creative"·"adventure"·"spectator") — /defaultgamemode 와 같은 저장 값. */
    default void setDefaultGameMode(String mode) { throw new UnsupportedOperationException("setDefaultGameMode"); }

    /**
     * {@link #serverSettings} 의 답. port 는 서버가 받는 포트(--port 가 있으면 그 값), levelType 은 server.properties 원문,
     * idleTimeout 은 분, resourcePack 은 server.properties 의 서버 리소스 팩(없으면 null), defaultGameMode 는 소문자 이름,
     * pluginsDirectory 는 플러그인 jar 폴더.
     */
    record ServerSettings(int port, String ip, String levelType, int maxWorldSize, boolean allowNether, boolean allowFlight, boolean hardcore,
                          boolean enforceWhitelist, int idleTimeout, int spawnProtection, boolean logIps, boolean enforceSecureProfile,
                          boolean acceptsTransfers, boolean hideOnlinePlayers, int maxChainedNeighborUpdates, ResourcePack resourcePack,
                          java.util.List<String> initialEnabledPacks, java.util.List<String> initialDisabledPacks, String defaultGameMode,
                          java.nio.file.Path pluginsDirectory) {}

    /** 서버 리소스 팩. prompt 는 JSON 글(없으면 null). */
    record ResourcePack(String url, String hash, boolean required, String prompt) {}

    /** Paper 전역 설정(GlobalConfiguration)에 비치는 서버 설정 값(furnace.properties). */
    default ServerGlobals serverGlobals() { return ServerGlobals.DEFAULT; }

    /**
     * <b>호환 어댑터 전용</b>: Paper·Spigot 설정에 있던 값의 지금 모습(furnace.properties 키 → 글자). 값이 바뀌기 전에는 같은 객체를 돌려준다.
     */
    default java.util.Map<String, String> paperSettings() { return java.util.Map.of(); }

    /** <b>호환 어댑터 전용</b>: 플러그인이 설정 객체의 값을 바꿨을 때 켜진 서버에 적용한다(파일은 안 바꾼다). 잘못된 값은 IllegalArgumentException. */
    default void setPaperSetting(String key, String value) {}

    /** <b>호환 어댑터 전용</b>: 전역 틱마다 부를 일을 더한다. */
    default void onGlobalTick(Runnable task) {}

    /** 그 월드의 슬라임 청크 시드(furnace.yml seeds.slime, 정하지 않았으면 바닐라 값). */
    default long slimeChunkSeed(org.domi.furnace.api.world.World world) { return 987234911L; }

    /**
     * velocitySecret: Velocity 모던 포워딩 비밀(빈 값이면 꺼짐). proxyProtocol: HAProxy PROXY 머리 받기. 길이 제한(limits.item.*)은 0 이면 제한 없음(바닐라).
     * bookSizeBytes·bookTotalPercent: 책 크기 제한(limits.book.*, 바이트 0 이면 꺼짐). tabSpam·recipeSpam: 요청 도배 제한(0 이면 꺼짐).
     */
    record ServerGlobals(String velocitySecret, boolean proxyProtocol, int displayNameLength, int loreLineLength, int bookPageLength, int bookAuthorLength,
                         int bookSizeBytes, int bookTotalPercent, int tabSpam, int recipeSpam) {
        public static final ServerGlobals DEFAULT = new ServerGlobals("", false, 0, 0, 0, 0, 2560, 98, 500, 20);

        public ServerGlobals {
            java.util.Objects.requireNonNull(velocitySecret, "velocitySecret");
        }
    }

    /**
     * <b>호환 어댑터 전용</b>: 엔티티 종류의 바닐라 고정 정보(바닐라 {@code EntityType} 의 몹 분류·소환 가능·멀리서 스폰 가능·불 면역). typeKey 는
     * "minecraft:zombie" 꼴. 모르는 종류는 바닐라 기본(MISC·소환 가능·멀리서 스폰 가능·불 면역 아님). 불안정.
     */
    default EntityTypeMeta entityTypeMeta(String typeKey) { throw new UnsupportedOperationException("entityTypeMeta"); }

    /** {@link #entityTypeMeta} 의 답. category 는 바닐라 몹 분류의 직렬화 이름("monster"·"creature"·…·"misc"). */
    record EntityTypeMeta(String category, boolean canSummon, boolean canSpawnFarFromPlayer, boolean fireImmune) {}

    /**
     * <b>호환 어댑터 전용</b>: 엔티티 종류의 바닐라 생성자 고정 값(크기·눈높이·고정 크기·추적 거리·갱신 주기·스폰 크기 배율·기능 집합·면역 블록·붙는 점).
     * typeKey 는 "minecraft:zombie" 꼴. 모르는 종류는 null. 불안정.
     */
    default EntityTypeProps entityTypeProps(String typeKey) { throw new UnsupportedOperationException("entityTypeProps"); }

    /** <b>호환 어댑터 전용</b>: 바닐라 {@code EntityType#trackDeltas} — 추적기가 속도를 보내는 종류인가. 서버가 모르는 종류는 false. */
    default boolean entityTrackDeltas(String typeKey) { return false; }

    /**
     * {@link #entityTypeProps} 의 답. features·immuneTo 는 이름("minecraft:vanilla"·"minecraft:wither_rose"),
     * attachments 는 붙는 점 종류(바닐라 EntityAttachment 소문자 이름)마다 점 목록 — 점은 {x, y, z}.
     */
    record EntityTypeProps(float width, float height, float eyeHeight, boolean fixed, int clientTrackingRange, int updateInterval,
                           float spawnDimensionsScale, java.util.List<String> features, java.util.List<String> immuneTo,
                           java.util.Map<String, java.util.List<double[]>> attachments) {}

    // ------------------------------------------------------------------ 엔티티

    /**
     * 엔티티를 가진 region 스레드에서 내부 객체를 type 으로 꺼내 action 을 돌린다. 엔티티를 따라가므로 다른 region 으로 넘어가도 된다.
     * 내부 객체는 플레이어면 {@code org.domi.furnace.server.entity.Player}, 그 밖에는 {@code org.domi.furnace.server.entity.Entity} 의 하위 클래스다.
     *
     * <p>엔티티가 사라졌으면 IllegalStateException 으로 완료한다.
     * 내부 객체가 type 이 아니면 ClassCastException 으로 완료한다(메시지에 실제 클래스 이름이 들어 있다).
     * action 이 받은 객체를 밖으로 들고 나가 다른 스레드에서 쓰지 않는다.
     */
    <H, T> CompletableFuture<T> withEntity(Entity entity, Class<H> type, Function<? super H, ? extends T> action);

    /** 돌려줄 값이 없는 {@link #withEntity}. */
    default <H> CompletableFuture<Void> runWithEntity(Entity entity, Class<H> type, Consumer<? super H> action) {
        return withEntity(entity, type, h -> {
            action.accept(h);
            return null;
        });
    }

    /**
     * 지금 스레드가 그 엔티티를 가진 region 스레드일 때만 내부 객체를 바로 돌려준다(예: 그 region 에서 발화한 이벤트 처리기 안, entityScheduler 작업 안).
     * 아니면 {@link org.domi.furnace.api.concurrent.ThreadOwnershipException} 을 던진다.
     * 이미 사라져 어느 region 도 갖지 않는 엔티티는 어느 스레드에서나 마지막 객체를 준다(그 객체도 없으면 IllegalStateException).
     * 종류가 다르면 ClassCastException 을 던진다.
     */
    <H> H entityNow(Entity entity, Class<H> type);

    /** 내부 엔티티(서버 Entity 또는 Player)를 API 핸들로 바꾼다. 그 엔티티를 가진 region 스레드에서만 되고, 아니면 ThreadOwnershipException 을 던진다. */
    Entity wrapEntity(Object internalEntity);

    // ------------------------------------------------------------------ 칸·region

    /**
     * 그 칸을 가진 region 스레드에서 그 region 의 레벨을 type 으로 꺼내 action 을 돌린다.
     * 레벨({@code org.domi.furnace.server.world.RegionLevel})로 블록, 블록 엔티티, 엔티티, 빛에 접근한다.
     * 청크가 로드돼 있지 않으면 IllegalStateException 으로 완료한다(청크를 만들지 않는다).
     * 레벨은 그 region 이 가진 칸만 다룬다. region 경계 너머 칸은 그 칸의 region 으로 따로 보낸다.
     */
    <H, T> CompletableFuture<T> withLevel(World world, BlockPos pos, Class<H> type, Function<? super H, ? extends T> action);

    /** 지금 스레드가 그 칸을 가진 region 스레드일 때만 그 레벨을 바로 돌려준다. 아니면 ThreadOwnershipException. */
    <H> H levelNow(World world, BlockPos pos, Class<H> type);

    // ------------------------------------------------------------------ 월드·서버 전체

    /**
     * 차원 월드의 내부 객체다({@code org.domi.furnace.server.world.World}. 차원 설정, 레지스트리, region 관리를 맡는다).
     * 아무 스레드에서 꺼낼 수 있지만, 그 객체 메서드의 스레드 규칙(블록·엔티티는 소유 region 에서)은 부르는 쪽이 지킨다.
     * 블록과 엔티티는 {@link #withLevel}·{@link #withEntity} 로 다룬다.
     */
    <H> H world(World world, Class<H> type);

    /** 서버 내부 객체({@code org.domi.furnace.server.ServerCore}). 아무 스레드에서 꺼낼 수 있지만 스레드 규칙은 {@link #world} 와 같다. */
    <H> H server(Class<H> type);

    /** 전역 스레드(게임 규칙·시간·날씨·점수판·명령처럼 region 밖 상태의 주인)에서 서버 내부 객체로 action 을 돌린다. */
    <H, T> CompletableFuture<T> withServer(Class<H> type, Function<? super H, ? extends T> action);

    /** 내부 월드를 API 월드로 바꾼다(아무 스레드). 모르는 객체면 IllegalArgumentException 을 던진다. */
    World wrapWorld(Object internalWorld);

    // ------------------------------------------------------------------ 청크 내부(N2a)

    /**
     * 청크 섹션·하이트맵·바이옴의 번호 단위 읽기 다리다. Bukkit·Paper 호환 계층의 NMS 청크 shim 이 쓴다(불안정하므로 일반 플러그인은 World API 를 쓴다).
     * 이 서버가 다리를 주지 않으면 UnsupportedOperationException 을 던진다.
     */
    default ChunkInternals chunks() { throw new UnsupportedOperationException("chunks"); }

    /** 패킷 값 ↔ 와이어 바이트 다리. 호환 계층의 NMS 패킷 코덱 shim 용이다(불안정). */
    default PacketCodecInternals packetCodec() { throw new UnsupportedOperationException("packetCodec"); }

    /** 블록 상태 속성 표 다리(N2b-6). 호환 계층의 NMS BlockState shim 용이다(불안정). */
    default BlockStateInternals blockStates() { throw new UnsupportedOperationException("blockStates"); }

    /** 임시 월드 다리(T-203). 호환 계층의 NMS ServerLevel 생성자용이다(불안정). */
    default ScratchWorlds scratchWorlds() { throw new UnsupportedOperationException("scratchWorlds"); }

    /** 지형지물 배치 다리(T-211). 호환 계층의 NMS ConfiguredFeature·PlacedFeature#place 용이다(불안정). */
    default FeatureInternals features() { throw new UnsupportedOperationException("features"); }

    /** 그 월드의 구조물 템플릿 저장소 다리. 호환 계층의 NMS StructureTemplateManager 용이다(불안정). */
    default TemplateStore templateStore(org.domi.furnace.api.world.World world) { throw new UnsupportedOperationException("templateStore"); }

    /** 서버 주 점수판(호환 계층의 NMS 점수판 다리). */
    default ScoreboardInternals scoreboards() { throw new UnsupportedOperationException("scoreboards"); }

    /** 서버 함수 라이브러리의 함수 이름("네임스페이스:경로", 바닐라 ServerFunctionLibrary.getFunctions 의 키). */
    default java.util.List<String> functionNames() { throw new UnsupportedOperationException("functionNames"); }

    /** 함수 태그 이름(바닐라 getAvailableTags). */
    default java.util.List<String> functionTagNames() { throw new UnsupportedOperationException("functionTagNames"); }

    /** 그 함수 태그에 든 함수 이름(태그 순서, 없으면 빈 목록 — 바닐라 getTag). */
    default java.util.List<String> functionTag(String tag) { throw new UnsupportedOperationException("functionTag"); }

    /**
     * 함수를 그 자리에서 실행한다(바닐라 ServerFunctionManager.execute — 인자로 인스턴스화해 새 최상위 실행, 실행 중인 명령 안이면 그 실행에 합친다).
     * permission 이 0 이상이면 그 권한으로, silent 면 출력을 숨긴다. 전역 스레드면 바로, 다른 스레드면 전역으로 넘겨 시작할 때까지 기다린다
     * (region 스레드는 서로 기다리지 않게 넘기기만 한다). 없는 함수면 false. 매크로 인자가 모자라면 바닐라처럼 조용히 실행하지 않는다(true).
     */
    default boolean runFunction(String id, org.domi.furnace.api.nbt.NbtCompound args, org.domi.furnace.api.command.CommandSourceView where,
                                int permission, boolean silent) {
        throw new UnsupportedOperationException("runFunction");
    }

    /**
     * <b>호환 어댑터 전용</b>(NMS {@code CommandDispatcher#execute}): 명령 한 줄(앞 '/' 없이)을 큐 없이 Brigadier 그대로 그 자리에서 읽고 실행해 결과 수를 돌려준다
     * (바닐라 디스패처 직접 실행 — 실행 중인 명령 안에서 불러도 바로 돈다). permission 이 0 이상이면 그 권한으로, silent 면 출력을 숨긴다.
     * 읽기·실행 오류는 바닐라 문구의 {@link org.domi.furnace.api.command.CommandParseException}. 전역 스레드면 바로, region 스레드가 아닌 다른 스레드면
     * 전역으로 넘겨 끝날 때까지 기다린다. region 스레드는 전역을 기다리지 않으므로(서로 기다림 방지) 큐에 넣고 0 을 돌려준다. 불안정.
     */
    default int executeCommand(String line, org.domi.furnace.api.command.CommandSourceView where, int permission, boolean silent) {
        throw new UnsupportedOperationException("executeCommand");
    }

    /**
     * <b>호환 어댑터 전용</b>(NMS {@code Commands#performPrefixedCommand}): 명령 한 줄을 서버 명령 큐로 실행한다(앞 '/' 는 떼고, 실패는 출처에 빨간 문구).
     * 아무 스레드 — 전역이 아니면 전역으로 넘기고 바로 돌아온다. 불안정.
     */
    default void performCommand(String line, org.domi.furnace.api.command.CommandSourceView where, int permission, boolean silent) {
        throw new UnsupportedOperationException("performCommand");
    }

    /**
     * <b>호환 어댑터 전용</b>(NMS {@code CommandDispatcher#parse} 의 서버 명령 그림자): 명령 한 줄을 서버 트리로 읽기만 해 본다.
     * 끝까지 읽히면 null, 아니면 바닐라 {@code Commands.validateParseResults} 와 같은 오류(문구·입력·커서). 아무 스레드. 불안정.
     */
    default org.domi.furnace.api.command.CommandParseException parseCommand(String line, org.domi.furnace.api.command.CommandSourceView where, int permission) {
        throw new UnsupportedOperationException("parseCommand");
    }

    /**
     * <b>호환 어댑터 전용</b>(NMS {@code CommandDispatcher#getCompletionSuggestions}): 서버 명령 트리로 line 의 cursor 자리 자동완성 후보(범위는 line 기준).
     * 아무 스레드(플러그인 자동완성은 각자 정한 스레드로 간다). 불안정.
     */
    default java.util.concurrent.CompletableFuture<java.util.List<org.domi.furnace.api.command.CommandBuilder.Suggestion>> suggestCommand(
            String line, int cursor, org.domi.furnace.api.command.CommandSourceView where, int permission) {
        throw new UnsupportedOperationException("suggestCommand");
    }

    /** <b>호환 어댑터 전용</b>: 루트 아래 그 이름 명령을 이 자리·권한이 쓸 수 있는가(바닐라 {@code CommandNode#canUse}). 없는 이름이면 false. 불안정. */
    default boolean canUseCommand(String name, org.domi.furnace.api.command.CommandSourceView where, int permission) {
        throw new UnsupportedOperationException("canUseCommand");
    }

    /** 플레이어 통계 다리(호환 계층 전용). */
    default StatsInternals stats() { throw new UnsupportedOperationException("stats"); }

    /** 접속자의 되살리기·내보내기 다리(호환 계층 전용). */
    default PlayerLifecycle lifecycle() { throw new UnsupportedOperationException("lifecycle"); }

    /** 채팅 다리(호환 계층 전용). */
    default ChatInternals chat() { throw new UnsupportedOperationException("chat"); }

    /** 접속 하나의 네트워크 스레드·패킷 길 다리(호환 계층 전용). 연결이 없는 플레이어(가짜 플레이어)면 null. */
    default ConnectionInternals connection(org.domi.furnace.api.entity.Player player) { throw new UnsupportedOperationException("connection"); }

    /**
     * <b>호환 어댑터 전용</b>: 새 접속의 통로가 만들어질 때와 그 접속이 게임에 들어갈 때 진짜 채널({@code io.netty.channel.Channel})을 받을 곳을 건다
     * (하나뿐, null 이면 뗀다). 패킷 하나의 본문([VarInt id][본문], 압축·암호화 없음)이 오가는 자리는
     * {@link #PACKET_BYTES_BEFORE} 바로 앞이다. 걸지 않으면 접속은 아무 비용도 내지 않는다. 불안정.
     */
    default void onChannelOpen(ChannelHook hook) { throw new UnsupportedOperationException("onChannelOpen"); }

    /**
     * <b>호환 어댑터 전용</b>: 플러그인이 만든 채널(Geyser 직접 연결의 프로세스 안 채널)을 서버의 새 접속으로 받는다 — 진짜 소켓 접속과 같은 처리기를
     * 달고 {@link #onChannelOpen} 걸개도 부른다. 그 채널의 네트워크 스레드, 등록 중(아직 아무것도 읽기 전)에 부른다. 불안정.
     *
     * @param remote 그 접속의 클라이언트 주소를 물을 때마다 부른다(null 을 돌려주면 채널의 주소)
     */
    default void acceptChannel(Object channel, java.util.function.Supplier<java.net.SocketAddress> remote) { throw new UnsupportedOperationException("acceptChannel"); }

    /** <b>호환 어댑터 전용</b>: {@link #onChannelOpen} 의 채널 하나의 단계와 받기 제한. 불안정. */
    default WireInternals wire(Object channel) { throw new UnsupportedOperationException("wire"); }

    /** {@link #onChannelOpen} 의 채널에서 서버의 접속 처리기 이름 — 이 바로 앞에 단 처리기가 압축을 푼 패킷 본문을 본다. */
    String PACKET_BYTES_BEFORE = "handler";

    /** <b>호환 어댑터 전용</b>: 서버가 접속 채널에 쓴 것이 미리 압축해 나눠 쓰는 패킷이면 그 속, 아니면 null. 불안정. */
    default SharedFrame sharedFrame(Object message) { throw new UnsupportedOperationException("sharedFrame"); }

    /** 레지스트리 늦은 쓰기 다리(호환 계층 전용 — NMS 바이옴 등록·태그 다시 묶기). */
    default RegistryInternals registries() { throw new UnsupportedOperationException("registries"); }

    /** 생성기 덮어쓰기 다리(호환 계층 전용 — NMS ChunkMap.worldGenContext 생성기 바꿔 끼우기). */
    default GeneratorInternals generators() { throw new UnsupportedOperationException("generators"); }

    /** <b>호환 어댑터 전용</b>: 레벨·레벨 데이터의 작은 자리들(예약 틱·게임 이벤트 듣는 이·예약 함수 등). 불안정. */
    default LevelInternals levels() { throw new UnsupportedOperationException("levels"); }

    /**
     * 데이터 팩 하나의 고르는 규칙·내용 정보(호환 계층의 NMS {@code Pack} 용): 고정 자리인가, 기본 자리가 위인가, 이 판에서 켜지는 overlay 폴더,
     * 클라이언트와 서로 아는 팩이면 그 이름(바닐라 KnownPack — 이름공간 minecraft, 없으면 null).
     */
    record PackPlacement(boolean fixedPosition, boolean defaultTop, java.util.List<String> overlays, String knownPackId) {}

    /** 그 팩의 {@link PackPlacement}(없는 팩이면 null). */
    default PackPlacement packPlacement(String id) { throw new UnsupportedOperationException("packPlacement"); }

    /** 바닐라 PackRepository.setSelected: 켤 목록을 바꾼다(필수 팩을 더하고 고정 자리 규칙대로 정렬, 다시 읽지는 않음). */
    default void packSetSelected(java.util.Collection<String> ids) { throw new UnsupportedOperationException("packSetSelected"); }

    /** 바닐라 PackRepository.addPack: 켤 목록 끝에 넣는다. 없는 팩이거나 이미 있으면 거짓. 다시 읽지는 않는다. */
    default boolean packAdd(String id) { throw new UnsupportedOperationException("packAdd"); }

    /** 바닐라 PackRepository.removePack: 켤 목록에서 뺀다(바닐라처럼 필수 팩도 뺀다 — 다음 setSelected 가 되돌린다). 다시 읽지는 않는다. */
    default boolean packRemove(String id) { throw new UnsupportedOperationException("packRemove"); }

    /**
     * 바닐라 MinecraftServer.reloadResources: 이 순서의 팩으로 데이터를 다시 읽는다. 새 데이터 적용·명령 트리 다시 알림·다시 읽기 이벤트까지 끝나면 완료.
     * plugin 이면 이벤트 까닭이 플러그인(아니면 명령).
     */
    default java.util.concurrent.CompletableFuture<Void> reloadDataPacks(java.util.Collection<String> ids, boolean plugin) {
        throw new UnsupportedOperationException("reloadDataPacks");
    }

    /** {@link #reloadDataPacks} 와 같고 다시 읽기 이벤트만 부르지 않는다(플러그인이 바닐라 다시 읽기 틀을 직접 돌린 때 — Paper 도 부르지 않는다). */
    default java.util.concurrent.CompletableFuture<Void> reloadDataPacksQuietly(java.util.Collection<String> ids) {
        throw new UnsupportedOperationException("reloadDataPacksQuietly");
    }

    // ------------------------------------------------------------------ 다시 읽히는 데이터 원문(2026-12-20, NMS MinecraftServer.resources 다리)

    /**
     * 서버 데이터 한 벌의 원문: {@code order} 는 서버 표 순서의 id 전부, 그 앞 {@code fromPacks} 개는 데이터 팩 파일에서 한꺼번에 읽은 것이고
     * 나머지는 그 뒤 플러그인이 더하거나 바꾼 차례다. {@code json} 은 원문 JSON 이 있는 id 만(id → JSON 글 — 원문이 없으면 플러그인이 API 값으로 더한 것).
     * 표가 같으면 같은 객체를 돌려주고, 다시 읽기·더하기·빼기 뒤에는 새 객체다(호환 계층이 같은 객체인지로 보기를 다시 만든다).
     */
    record DataSources(java.util.List<String> order, int fromPacks, java.util.Map<String, String> json) {}

    /** 지금 발전 과제 원문(데이터 팩 파일과 플러그인이 더한 과제 — 모두 원문이 있다). 서버에 데이터 팩이 없으면 null. */
    default DataSources advancementSources() { throw new UnsupportedOperationException("advancementSources"); }

    /** 지금 레시피 원문: 데이터 팩 파일에서 읽은 레시피만 원문이 있다(플러그인이 더한 레시피는 {@code recipes()} API 값). 서버에 데이터 팩이 없으면 null. */
    default DataSources recipeSources() { throw new UnsupportedOperationException("recipeSources"); }

    /** 서버가 처리한 플레이 패킷 수. */
    default long playPacketsProcessed() { throw new UnsupportedOperationException("playPacketsProcessed"); }

    /** 팩 하나의 파일을 연다(바닐라 {@code Pack.open}) — 켜지지 않은 팩도. 모르는 팩이면 null. 다 쓰면 닫는다. */
    default PackFiles packOpen(String id) { throw new UnsupportedOperationException("packOpen"); }

    /** 연 팩의 파일(읽기 전용). 데이터 팩이므로 {@code data/<이름공간>/<경로>} 와 루트 파일만. 경로 검사는 부르는 쪽 몫. */
    interface PackFiles extends AutoCloseable {
        /** 팩 루트의 파일("pack.mcmeta" 등), 없으면 null. */
        java.util.concurrent.Callable<java.io.InputStream> root(String path);

        java.util.concurrent.Callable<java.io.InputStream> resource(String namespace, String path);

        /** 폴더 아래 모든 파일. 첫 인자는 {@code 이름공간:경로}. */
        void list(String namespace, String dir, java.util.function.BiConsumer<String, java.util.concurrent.Callable<java.io.InputStream>> out);

        java.util.Set<String> namespaces();

        @Override
        void close();
    }

    /** 시련 생성기 구성 레지스트리({@code trial_spawner}, 1.21.2~)의 구성을 저장 꼴로. 모르는 이름이면 null. */
    default org.domi.furnace.api.nbt.NbtCompound trialSpawnerConfig(String id) { throw new UnsupportedOperationException("trialSpawnerConfig"); }

    /** 데이터 팩 trial_spawner 구성의 이름들(바닐라 등록 순서). */
    default java.util.List<String> trialSpawnerConfigIds() { throw new UnsupportedOperationException("trialSpawnerConfigIds"); }

    /** 연료 표를 통째로 바꾼다(아이템 번호 → 태우는 틱, 없는 아이템은 연료가 아님). 데이터 팩을 다시 읽으면 바닐라 표로 돌아간다. */
    default void fuelTable(java.util.Map<Integer, Integer> ticksByItem) { throw new UnsupportedOperationException("fuelTable"); }

    /** 지금 데이터 팩 자원(바닐라 {@code MinecraftServer.getResourceManager}) — 다시 읽을 때마다 새 객체. 서버에 데이터 팩이 없으면 null. */
    default DataResources dataResources() { throw new UnsupportedOperationException("dataResources"); }

    /** 켜진 데이터 팩 위의 자원 조회(바닐라 MultiPackResourceManager). id 는 {@code 이름공간:경로}(경로에 폴더·확장자 포함). */
    interface DataResources {
        /** 자원 하나: 낸 팩과 열기. */
        record Resource(String packId, java.util.concurrent.Callable<java.io.InputStream> open) {}

        /** 켜진 팩(아래 = 먼저 읽는 팩부터). */
        java.util.List<String> packIds();

        java.util.Set<String> namespaces();

        /** 가장 위 팩의 자원. */
        java.util.Optional<Resource> resource(String id);

        /** 같은 id 의 자원 전부(아래 → 위). */
        java.util.List<Resource> stack(String id);

        /** 폴더 아래 자원(가장 위의 것), id 순. 폴더가 '/' 로 끝나면 IllegalArgumentException(바닐라 문구). */
        java.util.Map<String, Resource> list(String dir, java.util.function.Predicate<String> accept);

        /** 폴더 아래 자원 스택, id 순. */
        java.util.Map<String, java.util.List<Resource>> listStacks(String dir, java.util.function.Predicate<String> accept);
    }
}
