import groovy.json.JsonOutput
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

fun prop(name: String): String = (project.findProperty(name) as String?)?.trim()
    ?: System.getenv(name)?.trim()
    ?: ""

fun optionalPropWithAlias(name: String, legacyName: String): String? =
    prop(name).ifBlank { prop(legacyName) }.ifEmpty { null }

fun buildConfigString(value: String): String {
    val escaped = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
    return "\"$escaped\""
}

val clawbotImageBaseUrl = prop("CLAWBOT_IMAGE_BASE_URL")
    .ifBlank { "https://cloud.omnimind.com.cn" }
val clawbotImageModel = prop("CLAWBOT_IMAGE_MODEL")
    .ifBlank { "gpt-image-2" }
val clawbotImageApiKey = prop("CLAWBOT_IMAGE_API_KEY")
val clawbotBaseUrl = prop("CLAWBOT_BASE_URL")
val clawbotCloudUrl = prop("CLAWBOT_CLOUD_URL").ifBlank { "https://na.omnimind.com.cn" }
val appUpdateWorkerUrl = prop("CLAWBOT_UPDATE_WORKER_URL")
    .ifBlank { "https://omnibot.omnimind.com.cn" }
val llmThuApiBase = prop("LLMTHU_API_BASE")
    .ifBlank { "https://llmapi.paratera.com" }
val llmThuApiKey = prop("LLMTHU_API_KEY")
val llmThuModel = prop("LLMTHU_MODEL")
    .ifBlank { "GLM-5.1" }
val bundleLlmThuProvider = prop("OOB_BUNDLE_LLMTHU_PROVIDER") == "1"
val clawbotProfile = prop("CLAWBOT_PROFILE").ifBlank { "main" }
require(clawbotProfile in setOf("main", "investor")) {
    "CLAWBOT_PROFILE must be main or investor: $clawbotProfile"
}
val isInvestorProfile = clawbotProfile == "investor"
val preferPackagedClawBotFlowRuntime =
    prop("OOB_PREFER_PACKAGED_CLAWBOT_FLOW_RUNTIME") == "1"
val clawbotAiGatewayUrl = prop("CLAWBOT_AI_GATEWAY_URL")
val resolvedClawBotBaseUrl = clawbotBaseUrl
    .ifBlank { "https://account.omnimind.com.cn" }
val resolvedClawBotAiGatewayUrl = clawbotAiGatewayUrl
    .ifBlank { "https://model-api.omnimind.com.cn" }

val webChatSourceDir = rootProject.file("webchat")
val webChatDistDir = File(webChatSourceDir, "dist")
val webChatAssetsRootDir = layout.buildDirectory.dir("generated/clawbot_assets").get().asFile
val webChatAssetsDir = File(webChatAssetsRootDir, "webchat")
val pluginSourceDir = rootProject.file("plugins")
val pluginCatalogFile = File(pluginSourceDir, "catalog.v1.json")
@Suppress("UNCHECKED_CAST")
val pluginCatalog = JsonSlurper().parse(pluginCatalogFile) as Map<String, Any?>
@Suppress("UNCHECKED_CAST")
val pluginCatalogEntries = pluginCatalog.getValue("plugins") as List<Map<String, Any?>>
val clawbotFlowCatalogEntry = pluginCatalogEntries.first {
    it["id"] == "com.clawbot.ai.flow"
}
@Suppress("UNCHECKED_CAST")
val clawbotFlowRuntimeSkill = clawbotFlowCatalogEntry.getValue("runtimeSkill") as Map<String, Any?>
val clawbotFlowPackagedArchivePath = clawbotFlowRuntimeSkill.getValue("packagedArchivePath").toString()
require(clawbotFlowPackagedArchivePath.startsWith("runtime-components/")) {
    "ClawBotFlow packagedArchivePath must be under runtime-components: $clawbotFlowPackagedArchivePath"
}
val clawbotFlowBaselineArchive = rootProject.file(
    "artifacts/${File(clawbotFlowPackagedArchivePath).name}",
)
val pluginAssetsRootDir = layout.buildDirectory.dir("generated/plugin_assets/$clawbotProfile")
    .get().asFile
val webChatPackageJson = File(webChatSourceDir, "package.json")
val webChatLockFile = File(webChatSourceDir, "pnpm-lock.yaml")
val webChatInstallMarker = File(webChatSourceDir, "node_modules/.modules.yaml")
val hostOs = System.getProperty("os.name").lowercase()

fun webChatPnpmCommand(arguments: String): List<String> = when {
    hostOs.contains("windows") -> listOf("cmd", "/c", "pnpm $arguments")
    hostOs.contains("mac") -> listOf("zsh", "-lc", "pnpm $arguments")
    else -> listOf("pnpm") + arguments.split(" ")
}

val installWebChatDependencies = tasks.register<Exec>("installWebChatDependencies") {
    group = "web chat"
    description = "Install the locked React WebChat build dependencies."
    workingDir(webChatSourceDir)
    commandLine(webChatPnpmCommand("install --frozen-lockfile"))
    inputs.files(webChatPackageJson, webChatLockFile)
    outputs.file(webChatInstallMarker)
}

val buildWebChatBundle = tasks.register<Exec>("buildWebChatBundle") {
    group = "web chat"
    description = "Build the React WebChat into a static Vite bundle."
    dependsOn(installWebChatDependencies)
    workingDir(webChatSourceDir)
    commandLine(webChatPnpmCommand("run build"))
    inputs.files(
        webChatPackageJson,
        webChatLockFile,
        File(webChatSourceDir, "tsconfig.json"),
        File(webChatSourceDir, "vite.config.ts"),
        File(webChatSourceDir, "index.html"),
        File(webChatSourceDir, "styles.css")
    )
    inputs.dir(File(webChatSourceDir, "src"))
    outputs.dir(webChatDistDir)
}

val syncWebChatBundle = tasks.register<Copy>("syncWebChatBundle") {
    group = "web chat"
    description = "Copy only the built React WebChat static files into Android assets."
    dependsOn(buildWebChatBundle)
    from(webChatDistDir)
    into(webChatAssetsDir)
    outputs.upToDateWhen { false }
    doFirst {
        // Always clear the dedicated generated root so an incremental build
        // cannot retain the removed Flutter Web/CanvasKit bundle.
        delete(webChatAssetsRootDir)
    }
}

val piAcpSourceDir = rootProject.file("tools/pi-acp")
fun piAcpNpmCommand(arguments: String): List<String> = when {
    hostOs.contains("windows") -> listOf("cmd", "/c", "npm $arguments")
    hostOs.contains("mac") -> listOf("zsh", "-lc", "npm $arguments")
    else -> listOf("npm") + arguments.split(" ")
}
val installPiAcpDependencies = tasks.register<Exec>("installPiAcpDependencies") {
    group = "agent runtime"
    description = "Install locked Pi adapter build dependencies without lifecycle scripts."
    workingDir(piAcpSourceDir)
    commandLine(piAcpNpmCommand("ci --ignore-scripts --no-audit --no-fund"))
    inputs.files(File(piAcpSourceDir, "package.json"), File(piAcpSourceDir, "package-lock.json"))
    outputs.file(File(piAcpSourceDir, "node_modules/.package-lock.json"))
}
val verifyPiAcpBundle = tasks.register<Exec>("verifyPiAcpBundle") {
    group = "agent runtime"
    description = "Reject an APK whose bundled Pi adapter differs from its source or lockfile."
    dependsOn(installPiAcpDependencies)
    workingDir(piAcpSourceDir)
    commandLine(piAcpNpmCommand("run package:check"))
    inputs.dir(File(piAcpSourceDir, "src"))
    inputs.dir(File(piAcpSourceDir, "scripts"))
    inputs.files(
        File(piAcpSourceDir, "package.json"), File(piAcpSourceDir, "package-lock.json"),
        File(piAcpSourceDir, "LICENSE"),
        File(piAcpSourceDir, "tsconfig.json"),
        file("src/main/assets/acp/install/pi.sh"), file("src/main/assets/acp/agents.json"),
    )
    val marker = layout.buildDirectory.file("pi-acp/verified").get().asFile
    outputs.file(marker)
    doLast { marker.parentFile.mkdirs(); marker.writeText("verified\n") }
}

val syncPluginAssets = tasks.register<Sync>("syncPluginAssets") {
    group = "plugin packaging"
    description = "Generate the packaged plugin catalog for the selected build profile."
    inputs.file(pluginCatalogFile)
    inputs.file(clawbotFlowBaselineArchive)
    inputs.property("clawbotProfile", clawbotProfile)
    from(pluginSourceDir)
    from(clawbotFlowBaselineArchive) {
        into("runtime-components")
    }
    into(pluginAssetsRootDir)
    exclude("catalog.v1.json")
    if (!isInvestorProfile) {
        exclude("clawbot-flow/**", "vibe-project/**", "clawbot-link-agent/**")
    }
    doFirst {
        delete(pluginAssetsRootDir)
    }
    doLast {
        @Suppress("UNCHECKED_CAST")
        val source = JsonSlurper().parse(pluginCatalogFile)
            as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val plugins = source.getValue("plugins") as List<Map<String, Any?>>
        val filteredPlugins = plugins.filter { plugin ->
            @Suppress("UNCHECKED_CAST")
            val profiles = plugin["profiles"] as? List<String>
                ?: listOf("main", "investor")
            clawbotProfile in profiles
        }
        val profileCatalog = LinkedHashMap(source).apply {
            this["plugins"] = filteredPlugins
        }
        File(pluginAssetsRootDir, "catalog.v1.json").writeText(
            JsonOutput.prettyPrint(JsonOutput.toJson(profileCatalog)) + "\n"
        )
    }
}

android {
    namespace = "com.clawbot.ai"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.clawbot.ai"
        minSdk = 29
        targetSdk = 37
        // Keep the Android version code monotonic for installable updates.
        versionCode = 23
        versionName = "0.7.0.7"
        buildConfigField("String", "IMAGE_BASE_URL", buildConfigString(clawbotImageBaseUrl))
        buildConfigField("String", "CLOUD_URL", buildConfigString(clawbotCloudUrl))
        buildConfigField("String", "IMAGE_MODEL", buildConfigString(clawbotImageModel))
        buildConfigField("String", "IMAGE_API_KEY", buildConfigString(clawbotImageApiKey))
        buildConfigField("String", "DEBUG_CLAWBOT_API_BASE", buildConfigString(""))
        buildConfigField("String", "DEBUG_CLAWBOT_API_KEY", buildConfigString(""))
        buildConfigField("String", "DEBUG_CLAWBOT_MODEL", buildConfigString(""))
        buildConfigField("String", "DEBUG_LLMTHU_API_BASE", buildConfigString(""))
        buildConfigField("String", "DEBUG_LLMTHU_API_KEY", buildConfigString(""))
        buildConfigField("String", "DEBUG_LLMTHU_MODEL", buildConfigString(""))
        buildConfigField("boolean", "ENABLE_LLMTHU_BOOTSTRAP", "false")
        buildConfigField("String", "CLAWBOT_PROFILE", buildConfigString(clawbotProfile))
        buildConfigField("boolean", "ALLOW_PACKAGED_PLUGIN_FALLBACK", "true")
        buildConfigField(
            "boolean",
            "PREFER_PACKAGED_CLAWBOT_FLOW_RUNTIME",
            preferPackagedClawBotFlowRuntime.toString(),
        )
        ndk {
            abiFilters.add("arm64-v8a")
        }

    }
    // Add the flavor dimension
    flavorDimensions += listOf("version", "edition")

    productFlavors {
        create("develop") {
            dimension = "version"
            buildConfigField("String", "BASE_URL", buildConfigString(resolvedClawBotBaseUrl))
            buildConfigField("String", "AI_GATEWAY_URL", buildConfigString(resolvedClawBotAiGatewayUrl))
            buildConfigField("String", "APP_UPDATE_WORKER_URL", buildConfigString(appUpdateWorkerUrl))
        }

        create("production") {
            dimension = "version"
            buildConfigField("String", "BASE_URL", buildConfigString(resolvedClawBotBaseUrl))
            buildConfigField("String", "AI_GATEWAY_URL", buildConfigString(resolvedClawBotAiGatewayUrl))
            buildConfigField("String", "APP_UPDATE_WORKER_URL", buildConfigString(appUpdateWorkerUrl))
        }

        create("standard") {
            dimension = "edition"
            buildConfigField("String", "APP_EDITION", "\"standard\"")
        }
    }
    signingConfigs {
        create("release") {
            // References to variables in global gradle.properties
            storeFile = optionalPropWithAlias(
                "CLAWBOT_RELEASE_STORE_FILE",
                "OMNI_RELEASE_STORE_FILE"
            )?.let { file(it) }
            storePassword = optionalPropWithAlias(
                "CLAWBOT_RELEASE_STORE_PWD",
                "OMNI_RELEASE_STORE_PWD"
            )
            keyAlias = optionalPropWithAlias(
                "CLAWBOT_RELEASE_KEY_ALIAS",
                "OMNI_RELEASE_KEY_ALIAS"
            )
            keyPassword = optionalPropWithAlias(
                "CLAWBOT_RELEASE_KEY_PWD",
                "OMNI_RELEASE_KEY_PWD"
            )

            // V2/V3 Signature of the configuration (minSdk=30)
            enableV1Signing = false
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            buildConfigField(
                "boolean",
                "ENABLE_LLMTHU_BOOTSTRAP",
                bundleLlmThuProvider.toString(),
            )
            if (bundleLlmThuProvider) {
                buildConfigField(
                    "String",
                    "DEBUG_LLMTHU_API_BASE",
                    buildConfigString(llmThuApiBase),
                )
                buildConfigField(
                    "String",
                    "DEBUG_LLMTHU_API_KEY",
                    buildConfigString(llmThuApiKey),
                )
                buildConfigField(
                    "String",
                    "DEBUG_LLMTHU_MODEL",
                    buildConfigString(llmThuModel),
                )
            }
            // Keep size/performance optimizations. Project rules disable only
            // identifier obfuscation; persisted JSON schemas remain explicit.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            signingConfig = signingConfigs.getByName("debug")
            // There is one installable debug app for device validation.  A
            // suffix here creates a second launcher entry beside the normal
            // package, which makes users switch between two identical APKs.
            applicationIdSuffix = ""
            isMinifyEnabled = false
            buildConfigField("boolean", "ENABLE_LLMTHU_BOOTSTRAP", "true")
            buildConfigField(
                "String",
                "DEBUG_LLMTHU_API_BASE",
                buildConfigString(llmThuApiBase)
            )
            buildConfigField(
                "String",
                "DEBUG_LLMTHU_API_KEY",
                buildConfigString(llmThuApiKey)
            )
            buildConfigField(
                "String",
                "DEBUG_LLMTHU_MODEL",
                buildConfigString(llmThuModel)
            )
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        dex {
            // Favor a small APK after Release R8 shrinking. Opt out for a
            // directly mappable DEX comparison with -PCLAWBOT_COMPRESS_DEX=false.
            useLegacyPackaging = providers.gradleProperty("CLAWBOT_COMPRESS_DEX")
                .map { it.toBooleanStrict() }
                .getOrElse(true)
        }
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += setOf(
                "**/libc++_shared.so"
            )
        }
        resources {
            excludes += setOf(
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties",
                "META-INF/MANIFEST.MF",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "DebugProbesKt.bin"
            )
        }
    }

    sourceSets {
        getByName("main") {
            assets.directories.addAll(
                listOf("../skills", pluginAssetsRootDir.path, webChatAssetsRootDir.path)
            )
        }
    }

    lint {
        // Using the lint.xml configuration of the project root directory
        lintConfig = file("../lint.xml")
        // Lint errors must fail the build (audit: no suppressed error gate).
        abortOnError = true
    }
}

// Release artifacts must never bake API keys/secrets into BuildConfig.
// Any secret-like String field (API_KEY/SECRET/TOKEN/PASSWORD/CREDENTIAL)
// with a non-placeholder value fails assemble/bundle for release variants.
androidComponents.onVariants { variant ->
    if (variant.buildType != "release") return@onVariants
    val variantName = variant.name
    val capitalized = variantName.replaceFirstChar { it.uppercase() }
    val generatedBuildConfig = layout.buildDirectory
        .file("generated/source/buildConfig/$variantName/com/clawbot/ai/BuildConfig.java")
    // Lazy string dependency: tasks.named() at configuration time fails
    // inside onVariants because sibling variants' generate tasks are not
    // registered yet ("generateDevelopStandardReleaseBuildConfig not found").
    val generateTaskName = "generate${capitalized}BuildConfig"
    val checkTask = tasks.register("check${capitalized}BuildConfigSecrets") {
        group = "verification"
        description = "Fails when $variantName BuildConfig carries secret-like values"
        dependsOn(generateTaskName)
        // Deliberately NO inputs.file: Gradle validates declared input paths
        // at execution time and fails with "Input file does not exist" before
        // doLast runs (release run 50023499366) — AGP's generated-source
        // layout differs from the historical path. Discover the file from the
        // generate task's outputs at execution time instead; with no inputs
        // the check re-runs on every build, which is what a security gate
        // should do.
        doLast {
            val generateOutputs = tasks.named(generateTaskName).get().outputs.files.files
            val file = generatedBuildConfig.get().asFile.takeIf { it.exists() }
                ?: generateOutputs
                    .asSequence()
                    .flatMap { root ->
                        if (root.isDirectory) root.walkTopDown() else sequenceOf(root)
                    }
                    .firstOrNull { it.name == "BuildConfig.java" }
                ?: throw GradleException(
                    "Generated BuildConfig missing for $variantName " +
                        "(looked in $generateOutputs)"
                )
            val secretName = Regex("(?i)(API_?KEY|SECRET|TOKEN|PASSWORD|CREDENTIAL)")
            val allowedValue = Regex("(?i)(|change_?me|placeholder|your[._-].*|null|none|example.*|redacted)")
            val fieldRegex = Regex("""public\s+static\s+final\s+String\s+(\w+)\s*=\s*"([^"]*)"\s*;""")
            val offenders = fieldRegex.findAll(file.readText())
                .filter { match ->
                    val name = match.groupValues[1]
                    val value = match.groupValues[2].trim()
                    secretName.containsMatchIn(name) && !allowedValue.matches(value)
                }
                .map { match -> match.groupValues[1] to match.groupValues[2] }
                .toList()
            if (offenders.isNotEmpty()) {
                val detail = offenders.joinToString(", ") { (name, value) ->
                    "$name (${value.length} chars, prefix '${value.take(4)}')"
                }
                throw GradleException(
                    "Release BuildConfig bakes secret-like values: $detail. " +
                        "API keys must be provided at runtime, never compiled into release artifacts."
                )
            }
        }
    }
    tasks.matching { it.name == "assemble$capitalized" || it.name == "bundle$capitalized" }
        .configureEach { dependsOn(checkTask) }
}

tasks.named("preBuild").configure {
    dependsOn(syncWebChatBundle, syncPluginAssets, verifyPiAcpBundle)
}
dependencies {
    implementation(libs.agent.client.protocol)
    implementation(project(":flutter"))
    implementation(project(":uikit"))
    implementation(project(":baselib"))
    implementation(project(":androidgui"))
    implementation(project(":clawbot-flow-android"))
    implementation(project(":core:main"))
    implementation(project(":core:terminal-view"))
    implementation(project(":core:terminal-emulator"))
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar","*.jar"))))
    implementation(project(":assists"))
//    implementation(project(":lib"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidsvg)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.kotlin.stdlib)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.work.runtime)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.shizuku.provider)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.gson)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.mcp.kotlin.sdk.server)
    testImplementation(libs.junit)
    testImplementation("org.mockito:mockito-core:5.20.0")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation(libs.okhttp.mockwebserver)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest )
}
