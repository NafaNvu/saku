import javax.inject.Inject

plugins { alias(libs.plugins.android.library) }

android {
    namespace = "nafa.nekolabs.saku.core.ffi"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    ndkVersion = "28.2.13676358" // r28 aligns native libraries to 16 KB by default
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // api: the generated bindings expose JNA types to Kotlin.
    api(libs.jna.get().toString() + "@aar")
}

/** Builds libsaku.so with cargo-ndk and generates the matching Kotlin bindings. */
abstract class BuildRust @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection
    @get:Internal abstract val rustDir: DirectoryProperty
    @get:Input abstract val abis: ListProperty<String>
    @get:Input abstract val ndkDir: Property<String>
    @get:OutputDirectory abstract val jniDir: DirectoryProperty
    @get:OutputDirectory abstract val kotlinDir: DirectoryProperty

    @TaskAction
    fun build() {
        val rust = rustDir.get().asFile
        fun cargo(vararg args: String) = exec.exec {
            workingDir = rust
            environment("ANDROID_NDK_HOME", ndkDir.get())
            environment("ANDROID_NDK_ROOT", ndkDir.get())
            commandLine(listOf("cargo") + args)
        }
        val targets = abis.get().flatMap { listOf("-t", it) }.toTypedArray()
        cargo("ndk", *targets, "--platform", "26", "-o", jniDir.get().asFile.path,
            "build", "--release", "--locked", "-p", "saku-ffi")
        // Bindings come from an unstripped host build, which keeps UniFFI metadata.
        cargo("build", "--locked", "-p", "saku-ffi", "--target-dir", "target/bindgen")
        cargo("run", "--locked", "-p", "uniffi-bindgen", "--", "generate",
            "--library", "target/bindgen/debug/${System.mapLibraryName("saku")}",
            "--language", "kotlin", "--no-format", "--out-dir", kotlinDir.get().asFile.path)
    }
}

val rustRoot = rootProject.layout.projectDirectory.dir("../rust")

androidComponents {
    onVariants { variant ->
        val task = tasks.register<BuildRust>("buildRust${variant.name.replaceFirstChar(Char::uppercase)}") {
            rustDir = rustRoot
            sources.from(fileTree(rustRoot) { exclude("target/**") })
            val x86 = variant.buildType == "debug" || providers.gradleProperty("emulatorAbi").isPresent
            abis = listOfNotNull("arm64-v8a", "armeabi-v7a", "x86_64".takeIf { x86 })
            ndkDir = androidComponents.sdkComponents.ndkDirectory.map { it.asFile.path }
        }
        variant.sources.jniLibs?.addGeneratedSourceDirectory(task, BuildRust::jniDir)
        variant.sources.kotlin?.addGeneratedSourceDirectory(task, BuildRust::kotlinDir)
    }
}
