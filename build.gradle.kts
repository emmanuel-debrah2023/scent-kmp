plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.hotswan.compiler) apply false
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "io.gitlab.arturbosch.detekt")

    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version.set("1.5.0")
        filter {
            exclude("**/generated/**")
            exclude("**/build/**")
            // The patterns above are matched relative to each source-set root, so they
            // miss KSP/Room output under build/generated that the KMP plugin registers
            // as a source directory. Match on the absolute path instead.
            exclude { it.file.absolutePath.contains("${File.separator}build${File.separator}") }
        }
    }

    dependencies {
        "detektPlugins"("io.gitlab.arturbosch.detekt:detekt-formatting:1.23.8")
    }

    configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        config.setFrom(rootProject.files("config/detekt/detekt.yml", "config/detekt/detekt-idioms.yml"))
        buildUponDefaultConfig = true
        ignoredBuildTypes = listOf("release")
    }

    // Give each source-set-specific detekt task (created by the KMP plugin) its own
    // per-module baseline so that runs don't overwrite each other.
    // Generated code (KSP/Room under build/generated) is registered as a source directory, so
    // exclude it by absolute path, as ktlint does above. It stays on the type-resolution
    // classpath either way.
    val generatedSources = org.gradle.api.specs.Spec<FileTreeElement> {
        it.file.absolutePath.contains("${File.separator}build${File.separator}")
    }
    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
        config.setFrom(rootProject.files("config/detekt/detekt.yml", "config/detekt/detekt-idioms.yml"))
        buildUponDefaultConfig = true
        // A task with no findings has no baseline file, and a missing one fails the task.
        project.file("config/detekt/baseline-${name}.xml").takeIf { it.exists() }?.let { baseline.set(it) }
        exclude(generatedSources)
    }
    // detektAndroidDebug only analyses the Android source sets: the plugin takes the compilation's
    // own kotlinSourceSets, which leave out the commonMain they depend on, so an `!!` there passed.
    // commonMain is compiled into the Android variant and resolves against the same classpath, so
    // add it. Unlike detektMetadataCommonMain this runs on a Linux host. Ordering matters: the
    // plugin's register action calls setSource, wiping a source added by an earlier configureEach,
    // and AGP only creates the variants (and so these tasks) in its own afterEvaluate. Registering
    // ours once AGP is applied queues it after AGP's.
    pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
        // The plain `detekt` task is what CI, gates.sh and the pre-push gate run. In a KMP module
        // it has no source by default, so give it iosMain (type resolution there needs a Mac host,
        // CI lint runs on Linux) and make it run the type-resolution tasks, which cover
        // commonMain, androidMain and, in shared, jvmMain.
        val iosMainSource = file("src/iosMain/kotlin")
        tasks.named<io.gitlab.arturbosch.detekt.Detekt>("detekt") {
            setSource(iosMainSource)
            dependsOn(tasks.matching { it.name == "detektAndroidDebug" || it.name == "detektJvmMain" })
        }
        tasks.named<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>("detektBaseline") {
            setSource(iosMainSource)
        }
        pluginManager.withPlugin("com.android.base") {
            afterEvaluate {
                tasks
                    .matching { it.name == "detektAndroidDebug" || it.name == "detektBaselineAndroidDebug" }
                    .configureEach { (this as SourceTask).source(project.file("src/commonMain/kotlin")) }
                // Fail loudly if a detekt upgrade changes that ordering: otherwise commonMain would
                // quietly drop out of type resolution again.
                tasks.matching { it.name == "detektAndroidDebug" }.configureEach {
                    val commonMain = "${File.separator}src${File.separator}commonMain${File.separator}"
                    doFirst {
                        check((this as SourceTask).source.files.any { commonMain in it.path }) {
                            "$path no longer analyses commonMain; see the root build.gradle.kts"
                        }
                    }
                }
            }
        }
    }
    tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach {
        config.setFrom(rootProject.files("config/detekt/detekt.yml", "config/detekt/detekt-idioms.yml"))
        buildUponDefaultConfig = true
        exclude(generatedSources)
        // Map baseline task name (e.g. detektBaselineMetadataCommonMain) to the matching
        // check task name (e.g. detektMetadataCommonMain) so both tasks share one baseline file.
        val checkTaskName = name.replace("detektBaseline", "detekt")
        baseline.set(project.file("config/detekt/baseline-${checkTaskName}.xml"))
    }
}
