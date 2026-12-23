package io.papermc.paper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.OptionalInt;
import net.kyori.adventure.key.Key;

/**
 * Paper 1.21.1 {@code ServerBuildInfoImpl}(레코드). Paper 는 서버 jar 매니페스트(Brand-Id·Build-Number·Git-*)에서 읽지만 Furnace 는 매니페스트가 없어
 * 같은 기본값을 쓴다: 브랜드 키 {@code papermc:paper}(Paper 호환 플러그인이 비교하는 값), 이름 "Furnace"({@code Bukkit.getName()} 과 같음),
 * 빌드 번호는 공개 빌드 이름의 번호, git 커밋은 서버 jar 매니페스트 값(개발 빌드는 번호 없음 → {@code 1.21.1-DEV}), 빌드 시각은 서버 부팅 시각.
 */
public record ServerBuildInfoImpl(
        Key brandId, String brandName, String minecraftVersionId, String minecraftVersionName,
        OptionalInt buildNumber, Instant buildTime, Optional<String> gitBranch, Optional<String> gitCommit) implements ServerBuildInfo {

    private static final Instant BOOT_TIME = Instant.now();
    private static final String BUILD_DEV = "DEV";

    public ServerBuildInfoImpl() {
        this(BRAND_PAPER_ID, "Furnace", net.minecraft.SharedConstants.getCurrentVersion().getId(), net.minecraft.SharedConstants.getCurrentVersion().getName(),
                org.domi.furnace.api.BuildVersion.current().map(v -> OptionalInt.of(v.number())).orElse(OptionalInt.empty()),
                BOOT_TIME, Optional.empty(), org.domi.furnace.api.BuildVersion.gitCommit().filter(c -> !c.isEmpty()));
    }

    @Override
    public boolean isBrandCompatible(final Key brandId) {
        return brandId.equals(this.brandId);
    }

    @Override
    public String asString(final StringRepresentation representation) {
        final StringBuilder sb = new StringBuilder();
        sb.append(this.minecraftVersionId);
        sb.append('-');
        if (this.buildNumber.isPresent()) sb.append(this.buildNumber.getAsInt());
        else sb.append(BUILD_DEV);
        final boolean hasGitBranch = this.gitBranch.isPresent();
        final boolean hasGitCommit = this.gitCommit.isPresent();
        if (hasGitBranch || hasGitCommit) sb.append('-');
        if (hasGitBranch && representation == StringRepresentation.VERSION_FULL) {
            sb.append(this.gitBranch.get());
            if (hasGitCommit) sb.append('@');
        }
        if (hasGitCommit) sb.append(this.gitCommit.get());
        if (representation == StringRepresentation.VERSION_FULL) {
            sb.append(' ');
            sb.append('(');
            sb.append(this.buildTime.truncatedTo(ChronoUnit.SECONDS));
            sb.append(')');
        }
        return sb.toString();
    }
}
