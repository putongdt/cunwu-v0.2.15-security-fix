# 村民议事 App 混淆规则（release）
# 保留行号用于崩溃还原（可选上传 mapping 文件到自己的服务器）
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Kotlin 协程
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# Compose 运行时反射较少，保留注解即可
-keepattributes *Annotation*
