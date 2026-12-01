# 添加项目特定的 ProGuard 规则
# 默认情况下，移除调试日志
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

# 保留 Gson 序列化所需的类
-keep class com.google.gson.** { *; }
-keep class com.xiaomi.vela.hapticmusic.model.** { *; }

# 保留 Kotlin 协程
-keep class kotlinx.coroutines.** { *; }

# 保留 Bluetooth 相关
-keep class android.bluetooth.** { *; }

# 保留 Media3 相关
-keep class androidx.media3.** { *; }

# 保留 Parcelable
-keep class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# 保留 Enum
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}