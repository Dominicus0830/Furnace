// SPDX-License-Identifier: GPL-3.0-only
// 멀티모듈 루트. 빌드 로직은 각 서브모듈이 보유한다.
import java.util.Properties
import org.gradle.process.CommandLineArgumentProvider

// V-01: 마인크래프트 판은 gradle/minecraft.properties 한 곳에서만 정한다. 서브모듈은 rootProject.extra["mc"] 로 읽는다.
extra["mc"] = Properties().apply { file("gradle/minecraft.properties").reader(Charsets.UTF_8).use { load(it) } }

// Furnace 빌드 버전 문자열: 가장 가까운 공개 빌드 태그에서 읽는다(docs/ops/version-tags.md).
//   태그 위       → 1.21.1-ember.12 (베타 1.21.1-smelt.140, 안정 1.21.1-305)
//   태그 뒤 n 커밋 → 1.21.1-ember.12+14.gabc1234
//   태그 없음     → 1.21.1-DEV-abc1234, git 없음 → 1.21.1-DEV
// `-PfurnaceBuildVersion=<이름>` 이면 그 값을 쓴다(공개 태그가 없는 저장소에서 릴리스 jar 를 만들 때).
// 서버 fatJar 의 Implementation-Version 이 되어 콘솔 첫 줄·/version·getVersion() 에 나온다. 서브모듈은 `rootProject.extra["furnaceBuildVersion"]`.
fun git(vararg a: String): String? = try {
    val p = ProcessBuilder(listOf("git") + a).directory(rootDir).redirectErrorStream(false).start()
    val out = p.inputStream.bufferedReader().readText().trim()
    p.errorStream.readBytes()
    if (p.waitFor() == 0 && out.isNotEmpty()) out else null
} catch (e: Exception) { null }
val furnaceGitCommit: String? = git("rev-parse", "--short=7", "HEAD")
val furnaceBuildVersion: String = providers.gradleProperty("furnaceBuildVersion").orNull ?: run {
    val mc = (extra["mc"] as Properties).getProperty("mc.version")
    // 이 마크 버전의 공개 빌드 태그만 본다. 마크 버전 이름만 있는 줄 끝 태그(1.21.1)는 빌드 번호가 없어 빠진다.
    val d = git("describe", "--tags", "--match", "$mc-*", "--long", "--dirty")
    val m = d?.let { Regex("""^(.+-(?:(?:ember|smelt)\.)?[1-9][0-9]*)-([0-9]+)-g([0-9a-f]+)(-dirty)?$""").matchEntire(it) }
    if (m != null) {
        val (name, ahead, sha, dirty) = m.destructured
        if (ahead == "0" && dirty.isEmpty()) name else "$name+$ahead.g$sha$dirty"
    } else {
        if (furnaceGitCommit != null) "$mc-DEV-$furnaceGitCommit" else "$mc-DEV"
    }
}
extra["furnaceBuildVersion"] = furnaceBuildVersion
extra["furnaceGitCommit"] = furnaceGitCommit ?: ""

// `./gradlew build` 는 테스트를 돌리지 않는다(테스트는 약 13분). 테스트는 따로 부른다:
//   ./gradlew -PskipOracle=true :furnace-server:test   (또는 check)
subprojects {
    // 빌드 캐시(gradle.properties)는 컴파일·생성 결과만 나눈다. 시험 결과는 기본으로 캐시하지 않는다:
    // 많은 시험이 docs/·gradle/·명세 파일을 작업 입력으로 선언하지 않고 직접 읽어서, 캐시가 "통과"를 거짓으로 되살릴 수 있다.
    // 시험 입력을 모두 선언한 뒤(또는 시험 영향 도구로 검증한 뒤) -PcacheTests 로 켠다.
    tasks.withType<Test>().configureEach {
        outputs.cacheIf("시험 캐시는 -PcacheTests 일 때만") { providers.gradleProperty("cacheTests").isPresent }
    }
    // 시험 임시 폴더(createTempDirectory 가 만드는 lt-dp*·o2-vanilla*·compat-scene-* 등)를 시험 JVM 마다 빌드 폴더 밑 전용 폴더로 보내고
    // 시험 앞뒤로 지운다. 시험이 /tmp 에 폴더 수천 개를 남겨 러너의 inode 가 100% 가 된 일(12-19)을 시험마다 하나씩 고치지 않고 한 곳에서 막는다.
    tasks.withType<Test>().configureEach {
        val tmp = layout.buildDirectory.dir("test-tmp/$name")
        doFirst { val f = tmp.get().asFile; f.deleteRecursively(); f.mkdirs() }
        jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-Djava.io.tmpdir=" + tmp.get().asFile.absolutePath) })
        // 실패하면 doLast 가 안 도는데, 남은 폴더는 같은 작업의 다음 실행 doFirst 가 지우고 /tmp 가 아니라 빌드 폴더 안이라 inode 를 오래 잡지 않는다
        doLast { tmp.get().asFile.deleteRecursively() }
    }
    // T-160: 시험이 실패하면 단언 메시지·기대값/실제값·스택을 콘솔(=CI 로그)에 그대로 남긴다.
    // 기본값(SHORT)은 "AssertionFailedError at X.java:227" 한 줄뿐이라 CI 에서만 가끔 실패하는 시험의 원인을 볼 수 없었다.
    tasks.withType<Test>().configureEach {
        testLogging {
            events(org.gradle.api.tasks.testing.logging.TestLogEvent.FAILED)
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            showExceptions = true
            showCauses = true
            showStackTraces = true
        }
    }
    plugins.withId("java") {
        afterEvaluate {
            tasks.findByName("build")?.setDependsOn(listOf("assemble"))
        }
    }
}
