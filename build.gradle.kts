plugins {
    application
    id("io.freefair.lombok") version "9.8.3"
    id("com.gradleup.shadow") version "9.6.1"
}

group = "org.example"
version = "1.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

application {
    mainClass = "org.example.AnalyzerCli"
}

repositories {
    mavenCentral()
}

val asmVersion = "9.11.1"

dependencies {
    implementation("org.ow2.asm:asm:$asmVersion")
    implementation("org.ow2.asm:asm-tree:$asmVersion")
    implementation("org.ow2.asm:asm-analysis:$asmVersion")
    implementation("org.ow2.asm:asm-util:$asmVersion")

    implementation("tools.jackson.core:jackson-databind:3.3.0")
    implementation("info.picocli:picocli:4.7.7")
    implementation("io.github.kusoroadeolu:clique-core:4.1.0")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<JavaExec>().configureEach {
    jvmArgs("-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8", "-Dsun.stderr.encoding=UTF-8")
}

tasks.shadowJar {
    archiveBaseName.set("analyzer")
    archiveClassifier.set("")
    manifest {
        attributes["Main-Class"] = application.mainClass.get()
    }
    exclude("org/example/coverage/**", "*.jar", "*.kt")
    mergeServiceFiles()
    filesMatching("META-INF/services/**") {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
}

val agentJar = tasks.register<Jar>("agentJar") {
    archiveBaseName.set("coverage-agent")
    archiveClassifier.set("")
    manifest {
        attributes["Premain-Class"] = "org.example.coverage.CoverageAgent"
    }
    from(sourceSets.main.map { it.output }) {
        include("org/example/coverage/**")
    }
}

tasks.assemble {
    dependsOn(agentJar)
}

tasks.test {
    dependsOn(agentJar)
    useJUnitPlatform()

    val agentArchive = agentJar.flatMap { it.archiveFile }
    val reportFile = layout.buildDirectory.file("reports/coverage/test-coverage.json")
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        val agentPath = agentArchive.get().asFile.absolutePath
        val outPath = reportFile.get().asFile.absolutePath
        listOf(
            "-Dcoverage.agent.jar=$agentPath",
            "-javaagent:$agentPath=includes=org.example,output=$outPath"
        )
    })

    jvmArgs("-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8", "-Dsun.stderr.encoding=UTF-8")
}
