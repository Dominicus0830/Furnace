package org.domi.furnace.server.plugin.library;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** H7d: Spigot 이름 대응표 재료 받기 — 고정 sha1(Mojang), BuildData 커밋·sha256 잠금(Spigot), 오프라인·손으로 둔 파일. 네트워크 대신 메모리 저장소. */
class SpigotMappingFilesTest {

    private static final Logger LOG = LoggerFactory.getLogger("SpigotMappingFilesTest");
    private static final String COMMIT = "0123456789abcdef0123456789abcdef01234567";
    private static final byte[] MOJANG = "net.minecraft.core.BlockPos -> jh:\n".getBytes(StandardCharsets.UTF_8);
    private static final String MOJANG_SHA1 = SpigotMappingFiles.hash("SHA-1", MOJANG);
    private static final URI MOJANG_URI = URI.create("https://mojang.test/v1/objects/" + MOJANG_SHA1 + "/server.txt");
    private static final URI VERSION_URI = URI.create("https://spigot.test/versions/" + GameVersion.RESOURCE_TAG + ".json");
    private static final URI RAW = URI.create("https://spigot.test/raw/");

    @TempDir
    Path tmp;

    private final Map<String, byte[]> repo = new HashMap<>();
    private final List<String> asked = new ArrayList<>();

    private void standardRepo(String classes, String members) {
        repo.put(MOJANG_URI.toString(), MOJANG);
        repo.put(VERSION_URI.toString(), ("{\"name\":\"4300\",\"refs\":{\"BuildData\":\"" + COMMIT + "\",\"Bukkit\":\"x\"}}").getBytes(StandardCharsets.UTF_8));
        repo.put(RAW + "info.json?at=" + COMMIT, ("{\"minecraftVersion\":\"" + GameVersion.MINECRAFT + "\",\"mappingsUrl\":\"https://piston-data.mojang.com/v1/objects/" + MOJANG_SHA1
                + "/server.txt\",\"classMappings\":\"bukkit-" + GameVersion.RESOURCE_TAG + "-cl.csrg\",\"memberMappings\":\"bukkit-" + GameVersion.RESOURCE_TAG + "-members.csrg\"}").getBytes(StandardCharsets.UTF_8));
        repo.put(RAW + "mappings/bukkit-" + GameVersion.RESOURCE_TAG + "-cl.csrg?at=" + COMMIT, classes.getBytes(StandardCharsets.UTF_8));
        repo.put(RAW + "mappings/bukkit-" + GameVersion.RESOURCE_TAG + "-members.csrg?at=" + COMMIT, members.getBytes(StandardCharsets.UTF_8));
    }

    private SpigotMappingFiles files(LibrarySettings s) {
        return new SpigotMappingFiles(s, tmp.resolve("cache"), (uri, max) -> {
            asked.add(uri.toString());
            byte[] b = repo.get(uri.toString());
            if (b != null && b.length > max) throw new IOException("too big");
            return b;
        }, MOJANG_URI, MOJANG_SHA1, MOJANG.length, VERSION_URI, RAW, LOG);
    }

    private static LibrarySettings online() { return LibrarySettings.DEFAULT; }

    @Test
    void downloadsVerifiesAndLocksThenReusesTheCache() throws Exception {
        standardRepo("jh net/minecraft/core/BlockPosition\n", "# 비어 있음\n");
        SpigotMappingFiles.Files3 f = files(online()).ensure();
        assertEquals(new String(MOJANG, StandardCharsets.UTF_8), Files.readString(f.mojang()));
        assertTrue(Files.readString(f.classes()).contains("BlockPosition"));
        String lock = Files.readString(f.mojang().resolveSibling(SpigotMappingFiles.LOCK));
        assertTrue(lock.contains("buildData=" + COMMIT), lock);
        assertTrue(lock.contains("classes.sha256=" + SpigotMappingFiles.hash("SHA-256", "jh net/minecraft/core/BlockPosition\n".getBytes(StandardCharsets.UTF_8))), lock);
        assertTrue(f.joined().contains(java.io.File.pathSeparator));

        asked.clear();
        files(online().withOffline(true)).ensure();
        assertTrue(asked.isEmpty(), "캐시가 맞으면 네트워크에 나가지 않는다(오프라인에서도 쓴다): " + asked);
    }

    @Test
    void mojangBytesMustMatchThePinnedSha1() {
        standardRepo("jh a/B\n", "");
        repo.put(MOJANG_URI.toString(), "tampered".getBytes(StandardCharsets.UTF_8));
        var e = assertThrows(LibraryResolver.LibraryException.class, () -> files(online()).ensure());
        assertTrue(e.getMessage().contains("differ from the pinned value"), e.getMessage());
        assertFalse(Files.exists(tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG + "/server.txt")), "틀린 바이트는 캐시에 남기지 않는다");
    }

    @Test
    void buildDataPointingAtAnotherMojangMappingIsRefused() {
        standardRepo("jh a/B\n", "");
        repo.put(RAW + "info.json?at=" + COMMIT, ("{\"mappingsUrl\":\"https://piston-data.mojang.com/v1/objects/ffff/server.txt\","
                + "\"classMappings\":\"c.csrg\",\"memberMappings\":\"m.csrg\"}").getBytes(StandardCharsets.UTF_8));
        var e = assertThrows(LibraryResolver.LibraryException.class, () -> files(online()).ensure());
        assertTrue(e.getMessage().contains(org.domi.furnace.api.GameVersion.MINECRAFT + " server mappings"), e.getMessage());
        // mappingsUrl 이 빠져 있어도 어느 Mojang 매핑용인지 모르므로 거부(검토 3)
        repo.put(RAW + "info.json?at=" + COMMIT, "{\"classMappings\":\"c.csrg\",\"memberMappings\":\"m.csrg\"}".getBytes(StandardCharsets.UTF_8));
        e = assertThrows(LibraryResolver.LibraryException.class, () -> files(online()).ensure());
        assertTrue(e.getMessage().contains(org.domi.furnace.api.GameVersion.MINECRAFT + " server mappings"), e.getMessage());
    }

    @Test
    void lockedSpigotFilesRefuseDifferentBytesOrCommit() throws Exception {
        standardRepo("jh net/minecraft/core/BlockPosition\n", "");
        SpigotMappingFiles.Files3 f = files(online()).ensure();
        // 캐시 파일이 바뀌고(지워지고) 저장소도 다른 바이트를 준다 → 잠금과 달라 거부
        Files.delete(f.classes());
        standardRepo("jh net/minecraft/core/Evil\n", "");
        var e = assertThrows(LibraryResolver.LibraryException.class, () -> files(online()).ensure());
        assertTrue(e.getMessage().contains("lock file"), e.getMessage());
        // 커밋이 바뀌어도 거부
        repo.put(VERSION_URI.toString(), "{\"refs\":{\"BuildData\":\"ffffffffffffffffffffffffffffffffffffffff\"}}".getBytes(StandardCharsets.UTF_8));
        e = assertThrows(LibraryResolver.LibraryException.class, () -> files(online()).ensure());
        assertTrue(e.getMessage().contains("BuildData commit differs from the record in the lock file"), e.getMessage());
    }

    @Test
    void offlineUsesHandPlacedFilesAndExplainsWhatIsMissing() throws Exception {
        var e = assertThrows(LibraryResolver.LibraryException.class, () -> files(online().withOffline(true)).ensure());
        assertTrue(e.getMessage().contains("offline") && e.getMessage().contains("server.txt"), e.getMessage());
        assertTrue(asked.isEmpty());

        Path dir = tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG);
        Files.createDirectories(dir);
        Files.write(dir.resolve(SpigotMappingFiles.MOJANG_FILE), MOJANG);
        Files.writeString(dir.resolve(SpigotMappingFiles.CLASSES_FILE), "jh x/Y\n");
        Files.writeString(dir.resolve(SpigotMappingFiles.MEMBERS_FILE), "");
        SpigotMappingFiles.Files3 f = files(online().withOffline(true)).ensure();
        assertEquals(dir.resolve(SpigotMappingFiles.CLASSES_FILE), f.classes());
        assertTrue(Files.readString(dir.resolve(SpigotMappingFiles.LOCK)).contains("buildData=manual"));
        assertTrue(asked.isEmpty());
    }

    // ------------------------------------------------------------------ 받기 실패 기억(백오프)

    private final java.util.concurrent.atomic.AtomicInteger networkCalls = new java.util.concurrent.atomic.AtomicInteger();

    /** 연결이 안 되는 저장소(방화벽): 호출마다 IOException. */
    private SpigotMappingFiles blocked(java.time.Instant now) {
        return new SpigotMappingFiles(online(), tmp.resolve("cache"), (uri, max) -> {
            networkCalls.incrementAndGet();
            throw new IOException("Connect timed out");
        }, MOJANG_URI, MOJANG_SHA1, MOJANG.length, VERSION_URI, RAW, LOG).withClock(java.time.Clock.fixed(now, java.time.ZoneOffset.UTC));
    }

    private SpigotMappingFiles healthy(java.time.Instant now) {
        return files(online()).withClock(java.time.Clock.fixed(now, java.time.ZoneOffset.UTC));
    }

    @Test
    void networkFailureIsRememberedAndNextStartsSkipTheWaitUntilBackoffEnds() throws Exception {
        java.time.Instant t0 = java.time.Instant.parse("2026-11-12T00:00:00Z");
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0).ensure());
        assertEquals(1, networkCalls.get(), "첫 시작은 시도한다");
        Path record = tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG).resolve(SpigotMappingFiles.FAILED);
        assertTrue(Files.isRegularFile(record));

        // 5분 뒤 다음 시작 — 아직 10분 안이라 네트워크에 나가지 않고 한 줄 안내(Backoff)만
        var e = assertThrows(SpigotMappingFiles.Backoff.class, () -> blocked(t0.plusSeconds(5 * 60)).ensure());
        assertEquals(1, networkCalls.get(), "기다림 안에는 나가지 않는다");
        assertTrue(e.getMessage().contains("1 times in a row") && e.getMessage().contains("the next attempt is in about 5 minutes") && e.getMessage().contains(record.toString()), e.getMessage());
        assertFalse(e.getMessage().contains("\n"), "한 줄");

        // 10분이 지나면 다시 시도(순간 실패는 오래 잠그지 않는다), 또 실패하면 1시간 → 6시간 → 24시간으로 늘어난다
        java.time.Instant t1 = t0.plusSeconds(11 * 60);
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t1).ensure());
        assertEquals(2, networkCalls.get());
        assertThrows(SpigotMappingFiles.Backoff.class, () -> blocked(t1.plusSeconds(59 * 60)).ensure());
        assertEquals(2, networkCalls.get(), "2번째 실패 뒤는 1시간 기다린다");
        java.time.Instant t2 = t1.plusSeconds(61 * 60);
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t2).ensure());
        assertEquals(3, networkCalls.get());
        var six = assertThrows(SpigotMappingFiles.Backoff.class, () -> blocked(t2.plusSeconds(3 * 3600)).ensure());
        assertTrue(six.getMessage().contains("about 3 hours"), "2시간이 넘으면 시간 단위로: " + six.getMessage());
        assertThrows(SpigotMappingFiles.Backoff.class, () -> blocked(t2.plusSeconds(5 * 3600)).ensure());
        java.time.Instant t3 = t2.plusSeconds(6 * 3600 + 60);
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t3).ensure());
        assertEquals(4, networkCalls.get());
        // 4번째 이후는 24시간 상한
        assertThrows(SpigotMappingFiles.Backoff.class, () -> blocked(t3.plusSeconds(23 * 3600)).ensure());
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t3.plusSeconds(24 * 3600 + 60)).ensure());
        assertEquals(5, networkCalls.get());
    }

    @Test
    void aFailureRecordFromTheFutureIsIgnored() throws Exception {
        java.time.Instant t0 = java.time.Instant.parse("2026-11-12T00:00:00Z");
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0.plusSeconds(365L * 86400)).ensure());   // 시계가 1년 앞서 있을 때 적힌 기록
        assertEquals(1, networkCalls.get());
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0).ensure());
        assertEquals(2, networkCalls.get(), "시계가 바로잡힌 뒤에는 미래 시각 기록으로 막지 않는다");
    }

    @Test
    void exhaustedRetriesOn5xxAreRememberedLikeConnectionFailures() throws Exception {
        java.time.Instant t0 = java.time.Instant.parse("2026-11-12T00:00:00Z");
        var down = new SpigotMappingFiles(online(), tmp.resolve("cache"), (uri, max) -> {
            networkCalls.incrementAndGet();
            throw new LibraryResolver.RetriesExhausted("HTTP 503 (" + uri + ")");
        }, MOJANG_URI, MOJANG_SHA1, MOJANG.length, VERSION_URI, RAW, LOG).withClock(java.time.Clock.fixed(t0, java.time.ZoneOffset.UTC));
        assertThrows(LibraryResolver.LibraryException.class, down::ensure);
        assertTrue(Files.isRegularFile(tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG).resolve(SpigotMappingFiles.FAILED)));
        assertThrows(SpigotMappingFiles.Backoff.class, () -> blocked(t0.plusSeconds(60)).ensure());
        assertEquals(1, networkCalls.get(), "재시도 끝에 포기한 서버를 시작마다 몇 초씩 다시 기다리지 않는다");
    }

    @Test
    void successOrHandPlacedFilesClearTheFailureRecord() throws Exception {
        java.time.Instant t0 = java.time.Instant.parse("2026-11-12T00:00:00Z");
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0).ensure());
        Path dir = tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG);
        Path record = dir.resolve(SpigotMappingFiles.FAILED);
        assertTrue(Files.isRegularFile(record));

        // 기다림 안이라도 캐시에 맞는 파일을 손으로 두면 받기를 건너뛰고 그 파일을 쓴다(기록도 지워진다)
        Files.write(dir.resolve(SpigotMappingFiles.MOJANG_FILE), MOJANG);
        Files.writeString(dir.resolve(SpigotMappingFiles.CLASSES_FILE), "jh x/Y\n");
        Files.writeString(dir.resolve(SpigotMappingFiles.MEMBERS_FILE), "");
        assertEquals(dir.resolve(SpigotMappingFiles.CLASSES_FILE), blocked(t0.plusSeconds(60)).ensure().classes());
        assertFalse(Files.exists(record));

        // 기록을 지우면(운영자가 직접) 바로 다시 시도한다
        Files.delete(dir.resolve(SpigotMappingFiles.CLASSES_FILE));
        Files.delete(dir.resolve(SpigotMappingFiles.MEMBERS_FILE));
        Files.delete(dir.resolve(SpigotMappingFiles.LOCK));
        Files.delete(dir.resolve(SpigotMappingFiles.MOJANG_FILE));
        networkCalls.set(0);
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0.plusSeconds(120)).ensure());
        assertEquals(1, networkCalls.get());
        Files.delete(record);
        assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0.plusSeconds(180)).ensure());
        assertEquals(2, networkCalls.get(), "지운 뒤에는 기다림 없이 시도한다");

        // 받기에 성공하면 기록이 사라진다
        standardRepo("jh net/minecraft/core/BlockPosition\n", "");
        healthy(t0.plusSeconds(86400L * 3)).ensure();
        assertFalse(Files.exists(record));
    }

    @Test
    void onlyConnectionFailuresAreRemembered_httpAndIntegrityFailuresAreNot() throws Exception {
        java.time.Instant t0 = java.time.Instant.parse("2026-11-12T00:00:00Z");
        Path record = tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG).resolve(SpigotMappingFiles.FAILED);
        // 404(없음) — 바로 알 수 있는 실패라 기록하지 않는다
        assertThrows(LibraryResolver.LibraryException.class, () -> healthy(t0).ensure());
        assertFalse(Files.exists(record));
        // 변조된 Mojang 바이트
        standardRepo("jh a/B\n", "");
        repo.put(MOJANG_URI.toString(), "tampered".getBytes(StandardCharsets.UTF_8));
        assertThrows(LibraryResolver.LibraryException.class, () -> healthy(t0).ensure());
        assertFalse(Files.exists(record));
        // HTTP 응답은 왔는데 쓸 수 없음(403 등)
        var http = new SpigotMappingFiles(online(), tmp.resolve("cache"), (uri, max) -> {
            throw new LibraryResolver.HttpStatusException("HTTP 403 (" + uri + ")");
        }, MOJANG_URI, MOJANG_SHA1, MOJANG.length, VERSION_URI, RAW, LOG).withClock(java.time.Clock.fixed(t0, java.time.ZoneOffset.UTC));
        assertThrows(LibraryResolver.LibraryException.class, http::ensure);
        assertFalse(Files.exists(record));
        // offline 은 네트워크를 안 쓰므로 기록하지 않는다
        assertThrows(LibraryResolver.LibraryException.class, () -> files(online().withOffline(true)).ensure());
        assertFalse(Files.exists(record));
    }

    @Test
    void unreadableOrUnwritableRecordNeverBlocksStartup() throws Exception {
        java.time.Instant t0 = java.time.Instant.parse("2026-11-12T00:00:00Z");
        Path dir = tmp.resolve("cache/spigot-mappings/" + GameVersion.RESOURCE_TAG);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(SpigotMappingFiles.FAILED), "failures=abc\nlast-failure-epoch-ms=zzz\n");   // 깨진 기록은 없는 것으로 본다
        standardRepo("jh net/minecraft/core/BlockPosition\n", "");
        assertEquals(dir.resolve(SpigotMappingFiles.CLASSES_FILE), healthy(t0).ensure().classes());
        // 기록 파일 자리에 폴더가 있어 쓸 수 없어도 원래 실패를 그대로 던진다(기록 실패가 시작을 막지 않는다)
        Files.delete(dir.resolve(SpigotMappingFiles.CLASSES_FILE));
        Files.delete(dir.resolve(SpigotMappingFiles.MEMBERS_FILE));
        Files.delete(dir.resolve(SpigotMappingFiles.LOCK));
        Files.createDirectory(dir.resolve(SpigotMappingFiles.FAILED));
        Files.writeString(dir.resolve(SpigotMappingFiles.FAILED).resolve("x"), "비어 있지 않은 폴더라 덮어쓸 수 없다");
        var e = assertThrows(LibraryResolver.LibraryException.class, () -> blocked(t0).ensure());
        assertTrue(e.getMessage().contains("Connect timed out"), e.getMessage());
    }
}
