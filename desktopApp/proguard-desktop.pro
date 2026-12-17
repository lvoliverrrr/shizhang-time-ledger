# 时账 TIME LEDGER — 桌面端（JVM）ProGuard 追加规则（Compose 插件自带 default-compose-desktop-rules.pro 之外）
# 目标：混淆 shared（com.shizhang.ledger.* 业务/UI 类）与 desktopApp 的类名/方法名，同时保持启动、序列化、JNA 反射可用。

-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod, RuntimeVisibleAnnotations

# 入口类（jpackage 以 MainKt 启动；RenderScreens/VaultProbe 为渲染/探针入口）
-keep class com.shizhang.ledger.desktop.MainKt { public static void main(java.lang.String[]); }
-keep class com.shizhang.ledger.desktop.RenderScreensKt { public static void main(java.lang.String[]); }
-keep class com.shizhang.ledger.desktop.VaultProbeKt { public static void main(java.lang.String[]); }

# kotlinx.serialization（与 Android R8 规则同源）：数据类本体可被改名，保留 Companion / serializer / $$serializer
-keep,includedescriptorclasses class com.shizhang.ledger.data.**$$serializer { *; }
-keepclassmembers class com.shizhang.ledger.data.** { *** Companion; }
-keepclassmembers class com.shizhang.ledger.data.** { kotlinx.serialization.KSerializer serializer(...); }
-keepclasseswithmembers class com.shizhang.ledger.data.** { kotlinx.serialization.KSerializer serializer(...); }

# JNA（Windows DPAPI）：接口方法名即 DLL 导出名（CryptProtectData / CryptUnprotectData），且经反射绑定
-keep class com.sun.jna.** { *; }
-keep interface com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-dontwarn com.sun.jna.**
-dontwarn java.awt.**