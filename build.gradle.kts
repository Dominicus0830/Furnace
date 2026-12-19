// SPDX-License-Identifier: GPL-3.0-only
// 멀티모듈 루트. 빌드 로직은 각 서브모듈이 보유한다.
import java.util.Properties
import org.gradle.process.CommandLineArgumentProvider

// V-01: 마인크래프트 판은 gradle/minecraft.properties 한 곳에서만 정한다. 서브모듈은 rootProject.extra["mc"] 로 읽는다.
extra["mc"] = Properties().apply { file("gradle/minecraft.properties").reader(Charsets.UTF_8).use { load(it) } }

// Furnace 빌드 버전 문자열: 가장 가까운 판 태그(`<MC>` 예: 1.21.1, 26.1)에서 읽는다(docs/ops/version-tags.md).
//   태그 위       → 1.21.1
//   태그 뒤 n 커밋 → 1.21.1+14.gabc1234
//   판 태그 없음/git 없음 → dev+abc1234 / dev
// 서버 fatJar 의 Implementation-Version 이 되어 콘솔 첫 줄·/version·getVersion() 에 나온다. 서브모듈은 `rootProject.extra["furnaceBuildVersion"]`.
val furnaceBuildVersion: String = run {
    fun git(vararg a: String): String? = try {
        val p = ProcessBuilder(listOf("git") + a).directory(rootDir).redirectErrorStream(false).start()
        val out = p.inputStream.bufferedReader().readText().trim()
        p.errorStream.readBytes()
        if (p.waitFor() == 0 && out.isNotEmpty()) out else null
    } catch (e: Exception) { null }
    val d = git("describe", "--tags", "--match", "[0-9]*.[0-9]*", "--long", "--dirty")
    val m = d?.let { Regex("""^([0-9]+(?:\.[0-9]+)+)-([0-9]+)-g([0-9a-f]+)(-dirty)?$""").matchEntire(it) }
    if (m != null) {
        val (ver, ahead, sha, dirty) = m.destructured
        if (ahead == "0" && dirty.isEmpty()) ver else "$ver+$ahead.g$sha$dirty"
    } else {
        val sha = git("rev-parse", "--short=7", "HEAD")
        if (sha != null) "dev+$sha" else "dev"
    }
}
extra["furnaceBuildVersion"] = furnaceBuildVersion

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
        // 시험이 실패해도 지우도록 finalizer 태스크로 지운다(doLast 는 실패하면 안 돈다)
        finalizedBy(tasks.register("removeTmpAfter${name.replaceFirstChar { it.uppercase() }}") { doLast { tmp.get().asFile.deleteRecursively() } })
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
