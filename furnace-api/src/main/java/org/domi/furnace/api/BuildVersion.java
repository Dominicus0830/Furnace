package org.domi.furnace.api;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.util.Optional;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 공개 빌드의 버전 이름(docs/ops/version-tags.md): {@code <마크 버전>-ember.<번호>}, {@code <마크 버전>-smelt.<번호>},
 * 안정 버전은 {@code <마크 버전>-<번호>}. 태그 뒤에 커밋이 더 있으면 {@code +<커밋 수>.g<식별값>[-dirty]} 가 붙는다.
 * 어느 것이 새것인지는 빌드 번호 숫자로만 가린다(글자 순서나 의미 버전 비교는 틀린다).
 */
public record BuildVersion(String minecraft, Stage stage, int number, boolean exact) {

    public enum Stage { EMBER, SMELT, STABLE }

    private static final Pattern NAME =
            Pattern.compile("([0-9]+(?:\\.[0-9]+)+)-(?:(ember|smelt)\\.)?([1-9][0-9]{0,8})(\\+[0-9]+\\.g[0-9a-f]+(?:-dirty)?)?");

    /** 버전 이름이 아니면(개발 빌드 {@code 1.21.1-DEV-…} 등) 빈 값. */
    public static Optional<BuildVersion> parse(String text) {
        if (text == null) return Optional.empty();
        Matcher m = NAME.matcher(text);
        if (!m.matches()) return Optional.empty();
        Stage stage = m.group(2) == null ? Stage.STABLE : "ember".equals(m.group(2)) ? Stage.EMBER : Stage.SMELT;
        return Optional.of(new BuildVersion(m.group(1), stage, Integer.parseInt(m.group(3)), m.group(4) == null));
    }

    /** 실행 중인 서버의 버전. 서버 jar 로 실행하지 않았거나 개발 빌드면 빈 값. */
    public static Optional<BuildVersion> current() {
        return parse(BuildVersion.class.getPackage().getImplementationVersion());
    }

    /** 서버 jar 매니페스트의 {@code Git-Commit}(커밋 식별값 앞 7자리). */
    public static Optional<String> gitCommit() {
        URL self = BuildVersion.class.getResource("BuildVersion.class");
        if (self == null) return Optional.empty();
        try {
            URLConnection c = self.openConnection();
            if (!(c instanceof JarURLConnection jar)) return Optional.empty();
            Manifest manifest = jar.getManifest();
            return manifest == null ? Optional.empty() : Optional.ofNullable(manifest.getMainAttributes().getValue("Git-Commit"));
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
