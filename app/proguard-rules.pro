# Project-specific R8 rules.
#
# Android framework components, JNI methods, WebView JavaScript interfaces,
# Parcelable implementations, and common Android libraries are covered by the
# optimized Android defaults or by dependency consumer rules. Keep this file
# limited to reflection that is owned by this application.

# Keep readable class/member names for this open-source app. Code optimization,
# dead-code elimination and resource shrinking remain enabled.
-dontobfuscate

# Runtime metadata used by Gson, Kotlin, and reflective generic type lookup.
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault
-keepattributes Signature,InnerClasses,EnclosingMethod

# FlutterEngineConnectionRegistry keys plugins by their concrete runtime class.
# Keep each FlutterPlugin implementation as a distinct class so R8 cannot merge
# unrelated plugins and make later registrations look like duplicates.
-keep,allowobfuscation,allowshrinking class * implements io.flutter.embedding.engine.plugins.FlutterPlugin {
    <init>(...);
}

# OkHttpManager resolves this value by its binary class and field names.
-keep class com.clawbot.ai.BuildConfig {
    public static final java.lang.String BASE_URL;
}

# Gson constructs these models reflectively. Keep their class identity,
# constructors and fields: keeping fields alone lets R8 erase generic targets,
# merge model classes or remove Kotlin default constructors. Unlisted methods
# remain eligible for shrinking and optimization.
-keep class com.clawbot.ai.agent.runtime.AcpAgentProfile {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.runtime.AcpAgentHealth {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.BuiltinSkillManifest {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.BuiltinSkillAsset {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.SkillRegistryEntry {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.AgentAlarmToolService$AlarmSoundSettings {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.AgentAlarmToolService$ExactAlarmRecordRaw {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.AgentAlarmToolService$ExactAlarmRecord {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.WorkspaceScheduledTaskScheduler$StoredTask {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.MemoryIndexEntry {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.PlatformEmbeddingGateway$EmbeddingResponse {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.agent.PlatformEmbeddingGateway$EmbeddingItem {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.mcp.RemoteMcpServerConfig {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.quicklog.QuickLogRecord {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.quicklog.QuickLogWidgetSettings {
    <init>(...);
    <fields>;
}
-keepclassmembers,allowoptimization class com.clawbot.ai.baselib.config.ModelSceneConfigCache$CacheData {
    <fields>;
}
-keepclassmembers,allowoptimization class com.clawbot.ai.baselib.config.ModelSceneConfigCache$Metadata {
    <fields>;
}
-keep class com.clawbot.ai.baselib.llm.OfficialVlmOperationConfig {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.baselib.llm.AiRequestLogEntry {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.baselib.llm.ModelProviderConfigStore$StoredModelProviderProfile {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.baselib.llm.SceneModelBindingEntry {
    <init>(...);
    <fields>;
}
-keep class com.clawbot.ai.baselib.util.RuntimeLogEntry {
    <init>(...);
    <fields>;
}

# Some persisted enums do not yet declare @SerializedName values.
-keepclassmembers,allowoptimization enum com.clawbot.ai.** {
    <fields>;
}

# Logback is an optional JVM logging backend and is not packaged on Android.
-dontwarn ch.qos.logback.**

# Ktor's IntelliJ debugger detector probes these JVM-only management APIs.
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
