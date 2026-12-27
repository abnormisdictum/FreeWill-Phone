import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.LibraryAndroidComponentsExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
    id("com.android.lint") version "9.5.3" apply false
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}

// What every module shares, so that a module's own build file only says what is special about it.
subprojects {
    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        pluginManager.apply("com.android.lint") // without it, lint passes over these modules
        dependencies {
            // Android has org.json built in; these modules only need it to compile and to be tested.
            "compileOnly"("org.json:json:20261213")
            "testImplementation"("org.json:json:20261213")
            "testImplementation"("junit:junit:4.13.2")
        }
    }
    pluginManager.withPlugin("com.android.library") {
        extensions.configure<LibraryExtension> {
            namespace = "freewill.${project.name}"
            compileSdk { version = release(37) { minorApiLevel = 2 } }
            defaultConfig { minSdk = 29 }
            testBuildType = "release"
            testOptions { unitTests.isIncludeAndroidResources = true }
        }
        extensions.configure<LibraryAndroidComponentsExtension> { withoutDebug() }
        dependencies {
            "testImplementation"("junit:junit:4.13.2")
            "testImplementation"("org.robolectric:robolectric:4.18.1")
        }
    }
    pluginManager.withPlugin("com.android.application") { extensions.configure<ApplicationAndroidComponentsExtension> { withoutDebug() } }
    if (path.startsWith(":modules:")) afterEvaluate {
        dependencies {
            "implementation"(project(":contracts"))
        }
    }
    tasks.withType<Test>().configureEach { maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1) }
    afterEvaluate { extensions.findByType<KotlinBaseExtension>()?.jvmToolchain(21) }
}

/** The app is only ever built as it is released, so that what is tested is what people get. */
fun AndroidComponentsExtension<*, *, *>.withoutDebug() = beforeVariants(selector().withBuildType("debug")) { it.enable = false }

/** Fails the build when the code breaks one of the project's rules that a machine can check. */
val checkRules = tasks.register("checkRules") {
    val code = fileTree(rootDir) { include("*/src/main/**/*.kt", "modules/*/src/main/**/*.kt", "modules/*/build.gradle.kts", "**/src/main/AndroidManifest.xml"); exclude("**/build/**") }
    val root = rootDir
    inputs.files(code)
    doLast {
        val network = Regex("""java\.net\.|javax\.net|openConnection|android\.net\.(http|wifi|Network|LocalSocket)|android\.webkit|okhttp|io\.ktor|DownloadManager|java\.nio\.channels\.\w*Socket|permission\.(INTERNET|ACCESS_NETWORK_STATE)(?!" tools:node="remove")""")
        val wrong = code.flatMap { file ->
            val path = file.relativeTo(root).invariantSeparatorsPath
            val text = file.readText()
            listOfNotNull(
                "$path uses the network: only modules/github may.".takeIf { network.containsMatchIn(text) && !path.startsWith("modules/github/") },
                "$path uses another module: modules may only use contracts.".takeIf { path.endsWith("build.gradle.kts") && "project(" in text },
            )
        }
        check(wrong.isEmpty()) { wrong.joinToString("\n") }
    }
}
subprojects { tasks.matching { it.name == "check" || it.name == "preBuild" }.configureEach { dependsOn(checkRules) } }
