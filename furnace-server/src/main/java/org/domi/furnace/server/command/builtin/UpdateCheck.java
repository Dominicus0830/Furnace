package org.domi.furnace.server.command.builtin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.api.BuildVersion;

/**
 * /version 을 칠 때만 GitHub 릴리스에서 같은 마크 버전의 가장 큰 빌드 번호를 찾는다(Paper 의 /version 새 버전 확인과 같은 때).
 * 공개 빌드에서만 돈다. 끄기: {@code -Dfurnace.update-check=false}. 실패하면 아무 말도 하지 않는다.
 */
public final class UpdateCheck {

    private static final URI RELEASES = URI.create("https://api.github.com/repos/Furnace-MC/Furnace/releases?per_page=100");
    private static final Pattern TAG = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
    private static final long CACHE_NANOS = TimeUnit.HOURS.toNanos(1);

    private static CompletableFuture<String> cached;
    private static long cachedAt;

    private UpdateCheck() {}

    /** 더 새 빌드. 공개 빌드가 아니거나 끈 때·더 새 것이 없을 때·확인하지 못한 때는 빈 값. */
    static CompletableFuture<Optional<BuildVersion>> newerThan(Optional<BuildVersion> running) {
        if (running.isEmpty() || !Boolean.parseBoolean(System.getProperty("furnace.update-check", "true"))) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return releases().thenApply(json -> newest(json, running.get()));
    }

    /** 릴리스 목록 JSON 에서 지금보다 빌드 번호가 큰 것 가운데 가장 큰 것. 다른 마크 버전은 보지 않는다. */
    public static Optional<BuildVersion> newest(String json, BuildVersion running) {
        BuildVersion best = null;
        Matcher m = TAG.matcher(json);
        while (m.find()) {
            Optional<BuildVersion> v = BuildVersion.parse(m.group(1));
            if (v.isEmpty() || !v.get().minecraft().equals(running.minecraft())) continue;
            if (v.get().number() > (best == null ? running.number() : best.number())) best = v.get();
        }
        return Optional.ofNullable(best);
    }

    private static synchronized CompletableFuture<String> releases() {
        long now = System.nanoTime();
        if (cached != null && !cached.isCompletedExceptionally() && now - cachedAt < CACHE_NANOS) return cached;
        cachedAt = now;
        HttpRequest request = HttpRequest.newBuilder(RELEASES).timeout(Duration.ofSeconds(5))
                .header("Accept", "application/vnd.github+json").header("User-Agent", "Furnace").build();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        cached = client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(r -> {
                    if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
                    return r.body();
                })
                .whenComplete((body, error) -> client.shutdown());
        return cached;
    }
}
