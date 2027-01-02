// SPDX-License-Identifier: GPL-3.0-only
// V-05: 바닐라 데이터 추출 도구 모듈. 바닐라 서버 jar 를 Mojang 공식 대응표(server mappings)로 이름을 풀어 두고,
// Mojang 이름으로 쓴 추출 도구(src/main/resources/exporters)를 그 위에서 돌려 `resources/**/<버전>` 데이터와 시험 정답표를 만든다.
// 서버 클래스·플러그인 API 와 이어진 곳이 없다 — 서버 실행 경로(핫패스)에 영향 0.
//
//   ./gradlew :vanilla-extract:run -Pmc=1.21.1                    전 도구 실행 → 이 모듈 build/out/<버전>/ 에 저장소 경로 그대로 쓴다
//   ./gradlew :vanilla-extract:run -Pmc=1.21.1 -Pmode=verify      같은 결과를 저장소의 커밋된 리소스와 견준다(.gz 는 푼 내용 비교)
//   ./gradlew :vanilla-extract:run -Pmc=1.21.2 -Pmode=install     저장소 resources 에 바로 덮어쓴다(새 판으로 올릴 때)
//   ./gradlew :vanilla-extract:run -Pmc=1.21.1 -Pmode=proof -PlegacyRef=<이전 도구가 있던 커밋>   전·후·커밋 비교 + 포팅 점검(V-05 증명)
//   -Pmode=verify -Ptools=tags,builtin-registries,block-tags,item-components,block-definitions,damage-types   옛 Java 도구가 없던 파이썬 6개만 커밋 파일과 견줌
//   -PtoolArgs="shape-vectors=<블록들>;shape-vectors=<이웃 블록들>;shape-vectors=<시도 수>;shape-vectors=<시드>"   shape-vectors 처럼 재료를 받는 도구의 인자
//   -Pmode=sig-table   서명표(T-227): 클래스·멤버 선언만 모은 표를 캐시에 만든다(-PsigPaperApi=true 는 paper-api, -PsigJar -PsigName 은 임의 jar)
//   -Pmode=body-table  본문 지문표: 메서드마다 모양·참조 해시만(판 사이 동작 변경 후보 — tools/compat/version-diff.py 가 읽는다)
//   -Pmode=packet-layout  패킷 코덱 추출기(T-252): 패킷 와이어 모양을 캐시에 쓴다(-PlayoutInstall=true 잠금 파일 저장소에 쓰기, -PlayoutVerify=true 커밋된 잠금과 견주기)
//   -Pmode=reports     데이터 생성기 보고서까지 준비(packets.json·registries.json 등)
//   -Ptools=block-attrs,block-light   일부 도구만   -Plist=true   도구 목록   -Pcache=<폴더>   내려받기 캐시   -PjavaHome=<JAVA_HOME>   실행 JDK
// 바닐라 jar·대응표·내려받은 결과는 캐시 폴더에만 둔다(EULA — 커밋하지 않는다).
plugins {
    id("application")
}

repositories { mavenCentral() }

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    implementation("org.ow2.asm:asm:9.8")
    implementation("org.ow2.asm:asm-commons:9.8")
    implementation("com.google.code.gson:gson:2.13.1")
    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("org.domi.furnace.tools.extract.Main")
}

tasks.test {
    useJUnitPlatform()
    enableAssertions = true
}

tasks.named<JavaExec>("run") {
    // 저장소 루트에서 실행한 것처럼 동작하도록 작업 폴더를 루트로 둔다.
    workingDir = rootProject.projectDir
    val a = mutableListOf<String>()
    (findProperty("mc") as String?)?.let { a += listOf("--mc", it) }
    (findProperty("mode") as String?)?.let { a += listOf("--mode", it) }
    (findProperty("tools") as String?)?.let { a += listOf("--tools", it) }
    (findProperty("cache") as String?)?.let { a += listOf("--cache", it) }
    // 도구를 돌리는 JDK. 채움표·패킷 모양은 바닐라 클래스를 이 JVM 안에 올리므로 실행기도 같은 JDK 로 띄운다(26.x 는 25)
    (findProperty("javaHome") as String?)?.let { a += listOf("--java-home", it); setExecutable("$it/bin/java") }
    (findProperty("out") as String?)?.let { a += listOf("--out", it) }
    (findProperty("serverJar") as String?)?.let { a += listOf("--server-jar", it) }
    (findProperty("mappings") as String?)?.let { a += listOf("--mappings", it) }
    (findProperty("legacyRef") as String?)?.let { a += listOf("--legacy-ref", it) }
    // 도구별 추가 인자: -PtoolArgs="shape-vectors=a,b;shape-vectors=c,d;shape-vectors=50;shape-vectors=1" (세미콜론으로 여러 개)
    (findProperty("toolArgs") as String?)?.split(";")?.filter { it.isNotBlank() }?.forEach { a += listOf("--tool-arg", it.trim()) }
    (findProperty("protocol") as String?)?.let { a += listOf("--protocol", it) }
    // 서명표(-Pmode=sig-table): -PsigJar=<jar> -PsigName=<이름> [-PsigPrefix=a/,b/]  또는  -PsigPaperApi=true
    (findProperty("sigJar") as String?)?.let { a += listOf("--sig-jar", it) }
    (findProperty("sigName") as String?)?.let { a += listOf("--sig-name", it) }
    (findProperty("sigPrefix") as String?)?.let { a += listOf("--sig-prefix", it) }
    (findProperty("sigPaperApi") as String?)?.let { if (it != "false") a += "--sig-paper-api" }
    // 서명 관문(-Pmode=sig-gate): -PsigShims=<shim 클래스 폴더> -PsigBaseline=<기준선> [-PsigBaselineWrite=true] [-PsigReport=<md>]
    (findProperty("sigShims") as String?)?.let { a += listOf("--sig-shims", it) }
    (findProperty("sigBaseline") as String?)?.let { a += listOf("--sig-baseline", it) }
    (findProperty("sigBaselineWrite") as String?)?.let { if (it != "false") a += "--sig-baseline-write" }
    (findProperty("sigBaselinePrune") as String?)?.let { if (it != "false") a += "--sig-baseline-prune" }   // 러너 관문: 낡은 줄만 지운다
    (findProperty("sigReport") as String?)?.let { a += listOf("--sig-report", it) }
    // 패킷 코덱 추출기(-Pmode=packet-layout): -PlayoutInstall=true 는 중립 잠금 파일을 저장소에 쓰고, -PlayoutVerify=true 는 커밋된 것과 견준다
    (findProperty("layoutInstall") as String?)?.let { if (it != "false") a += "--layout-install" }
    (findProperty("layoutVerify") as String?)?.let { if (it != "false") a += "--layout-verify" }
    (findProperty("list") as String?)?.let { if (it != "false") a += "--list" }
    args = a
}

// T-238: 바닐라 데이터 생성기 보고서를 만든다(캐시에 있으면 재사용). :furnace-server:vanillaReportsTest 가 먼저 부른다. 캐시 위치는 -Pcache 또는 FURNACE_VANILLA_CACHE.
tasks.register<JavaExec>("prepareVanillaReports") {
    group = "verification"
    description = "바닐라 서버 jar 로 데이터 생성기 보고서(blocks·packets·registries·commands.json)를 캐시에 만든다"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.domi.furnace.tools.extract.Main")
    workingDir = rootProject.projectDir
    val mc = (rootProject.extra["mc"] as java.util.Properties).getProperty("mc.version")
    val a = mutableListOf("--mc", mc, "--mode", "reports")
    (findProperty("cache") as String?)?.let { a += listOf("--cache", it) }
    (findProperty("javaHome") as String?)?.let { a += listOf("--java-home", it) }
    args = a
}

// T-235: 차분 시험용 — Mojang 이름 서버 jar·라이브러리만 준비하고(데이터 생성기 없음) 경로를 <캐시>/<판>/vanilla-classpath.txt 에 적는다.
// :furnace-compat-paper:vanillaDiffTest 가 먼저 부른다. 캐시 위치는 -Pcache 또는 FURNACE_VANILLA_CACHE.
tasks.register<JavaExec>("prepareVanillaJars") {
    group = "verification"
    description = "바닐라 서버 jar 를 Mojang 이름으로 풀어 캐시에 두고 클래스패스 목록을 적는다(T-235)"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.domi.furnace.tools.extract.Main")
    workingDir = rootProject.projectDir
    val mc = (rootProject.extra["mc"] as java.util.Properties).getProperty("mc.version")
    val a = mutableListOf("--mc", mc, "--mode", "jars")
    (findProperty("cache") as String?)?.let { a += listOf("--cache", it) }
    args = a
}

// 바닐라 서버 jar 의 데이터 파일을 tools/vanilla-data/server-<판>/ 에 푼다(.gitignore). 서버의 자원(worldgen·언어 파일)과 시험이 읽는다.
// 저장소에는 Mojang 파일을 두지 않는다. jar 는 캐시에 한 번만 받는다(-Pcache 또는 FURNACE_VANILLA_CACHE).
tasks.register<JavaExec>("vanillaData") {
    group = "build"
    description = "바닐라 서버 jar 의 data/·assets/ 를 tools/vanilla-data/server-<판>/ 에 푼다"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.domi.furnace.tools.extract.Main")
    workingDir = rootProject.projectDir
    val mc = (rootProject.extra["mc"] as java.util.Properties).getProperty("mc.version")
    val out = rootProject.file("tools/vanilla-data/server-$mc")
    val a = mutableListOf("--mc", mc, "--mode", "data", "--out", out.absolutePath)
    (findProperty("cache") as String?)?.let { a += listOf("--cache", it) }
    args = a
    inputs.property("mc", mc)
    outputs.dir(out)
    outputs.cacheIf("Mojang 파일은 빌드 캐시에도 넣지 않는다") { false }
}

// T-228: 서명 관문 — 컴파일한 호환 계층 shim 의 선언을 기준 서명표(바닐라·Paper 서버·라이브러리)와 맞대 기준선과 견준다.
// 서명표는 tools/compat/sig-tables.sh 가 캐시에 만든다(없으면 건너뛰지 않고 실패). 기준선을 다시 쓰려면 -PsigBaselineWrite=true.
tasks.register<JavaExec>("signatureGate") {
    group = "verification"
    description = "shim 클래스 선언 ↔ 기준 서명표 차이를 기준선(furnace-compat-paper/src/test/resources/shim-signature-baseline.txt)과 견준다"
    dependsOn(":furnace-compat-paper:classes")
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.domi.furnace.tools.extract.Main")
    workingDir = rootProject.projectDir
    val mc = (rootProject.extra["mc"] as java.util.Properties).getProperty("mc.version")
    val compat = project(":furnace-compat-paper")
    val a = mutableListOf(
        "--mc", mc, "--mode", "sig-gate",
        "--sig-shims", compat.layout.buildDirectory.dir("classes/java/main").get().asFile.absolutePath,
        "--sig-baseline", compat.file("src/test/resources/shim-signature-baseline.txt").absolutePath,
        "--sig-report", layout.buildDirectory.file("reports/signature-gate.md").get().asFile.absolutePath)
    (findProperty("sigBaselineWrite") as String?)?.let { if (it != "false") a += "--sig-baseline-write" }
    // 러너 관문·병합 열차: 이제 같아진 낡은 줄만 지운다(-PsigBaselinePrune=true). 이 작업에 빠져 있어 지우지 못하고 실패했다(12-16 열차)
    (findProperty("sigBaselinePrune") as String?)?.let { if (it != "false") a += "--sig-baseline-prune" }
    (findProperty("cache") as String?)?.let { a += listOf("--cache", it) }
    args = a
}

// 첫 기동 표 만들기: 배포 jar 에는 표 대신 이 모듈과 미리 컴파일한 추출기를 싣는다(furnace-server fatJar). 컴파일에 바닐라 jar 가 필요해
// 빌드 때 Mojang 에서 내려받는다(결과 class 에는 Mojang 코드가 없다). 캐시 위치는 -Pcache 또는 FURNACE_VANILLA_CACHE.
val mcVersion = (rootProject.extra["mc"] as java.util.Properties).getProperty("mc.version")
val exporterClasses = layout.buildDirectory.dir("tablegen/exporters")
val compileExporters = tasks.register<JavaExec>("compileExporters") {
    description = "표 추출기를 컴파일한다"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.domi.furnace.tools.extract.TableGen")
    val cache = (findProperty("cache") as String?) ?: System.getenv("FURNACE_VANILLA_CACHE")
        ?: "${System.getProperty("user.home")}/.cache/furnace-vanilla-extract"
    args = listOf("compile", mcVersion, cache, exporterClasses.get().asFile.absolutePath)
    inputs.files(sourceSets["main"].runtimeClasspath)
    inputs.property("mc", mcVersion)
    outputs.dir(exporterClasses)
}

tasks.jar {
    manifest { attributes("Main-Class" to "org.domi.furnace.tools.extract.TableGen") }
}

val tablegenBundle = tasks.register<Sync>("tablegenBundle") {
    into(layout.buildDirectory.dir("tablegen/bundle"))
    into("lib") {
        from(tasks.jar)
        from(configurations.runtimeClasspath)
    }
    into("exporters") { from(compileExporters) }
    // 서버가 실린 자원을 하나씩 꺼낼 수 있게 파일 목록을 함께 쓴다(lib 의 첫 jar 가 이 모듈이어야 Main-Class 를 찾는다)
    doLast {
        val root = destinationDir
        val names = root.walkTopDown().filter { it.isFile && it.name != "index.txt" }
            .map { it.relativeTo(root).invariantSeparatorsPath }.sorted().toList()
        root.resolve("index.txt").writeText(names.joinToString("\n", postfix = "\n"))
    }
}

val tablegenElements by configurations.creating { isCanBeConsumed = true; isCanBeResolved = false }
artifacts { add(tablegenElements.name, layout.buildDirectory.dir("tablegen/bundle")) { builtBy(tablegenBundle) } }
