// SPDX-License-Identifier: GPL-3.0-only
// 옛 판 데이터 변환(버전업 M6): PaperMC DataConverter 를 가져와(src/vendor — tools/datafix/vendor.sh) Furnace NBT 에 맞춘 모듈.
// 서버 모듈은 이 모듈을 컴파일 때 보지 않는다. jar 째로 서버 jar 에 실리고, 옛 데이터를 만났을 때만 꺼내 올린다(DataUpgrade).
plugins { id("java") }

repositories { mavenCentral() }

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

sourceSets.main { java.srcDir("src/vendor/java") }

// 서버에 없는 라이브러리만 함께 싣는다(버전은 바닐라 1.21.1 과 같다). gson·slf4j 는 서버 것을, Guava 는 서버 jar 가 이미 싣는 것(META-INF/furnace/libraries)을 쓴다.
val embeddedLibraries by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

dependencies {
    embeddedLibraries("it.unimi.dsi:fastutil-core:8.5.12")
    embeddedLibraries("org.apache.commons:commons-lang3:3.14.0")
    compileOnly(project(":furnace-api"))
    compileOnly(project(":furnace-server"))
    compileOnly("com.google.code.gson:gson:2.11.0")
    compileOnly("org.slf4j:slf4j-api:2.0.16")
    compileOnly("it.unimi.dsi:fastutil-core:8.5.12")
    compileOnly("com.google.guava:guava:32.1.2-jre")
    compileOnly("org.apache.commons:commons-lang3:3.14.0")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:-deprecation,-unchecked")
}

// 서버 jar 에 싣는 묶음: META-INF/furnace/datafix/ 에 jar 그대로와 이름 색인. 풀지 않으므로 서버 로더는 이 클래스들을 보지 않는다.
val datafixIndex = tasks.register("datafixIndex") {
    dependsOn(tasks.jar)
    val out = layout.buildDirectory.file("datafix-index/META-INF/furnace/datafix/index.txt")
    val jars = files(tasks.jar, embeddedLibraries)
    inputs.files(jars)
    outputs.file(out)
    doLast {
        val f = out.get().asFile
        f.parentFile.mkdirs()
        f.writeText(jars.files.map { it.name }.sorted().joinToString("\n", postfix = "\n"))
    }
}
val embeddedJar = tasks.register<Jar>("embeddedJar") {
    archiveFileName = "furnace-datafix-embedded.jar"
    destinationDirectory = layout.buildDirectory.dir("embedded")
    into("META-INF/furnace/datafix") { from(tasks.jar); from(embeddedLibraries) }
    from(layout.buildDirectory.dir("datafix-index"))
    dependsOn(datafixIndex)
}
val embeddedElements by configurations.creating {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts { add("embeddedElements", embeddedJar) }
