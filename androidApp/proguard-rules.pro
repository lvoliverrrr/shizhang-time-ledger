# 时账 TIME LEDGER — R8 规则
# 原则：只保留序列化 / Compose / Manifest 组件必需项，其余业务类名全部混淆。

-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt

# kotlinx.serialization：保留生成的 serializer（数据类本身可被混淆/改名）
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.shizhang.ledger.data.**$$serializer { *; }
-keepclassmembers class com.shizhang.ledger.data.** {
    *** Companion;
}
-keepclassmembers class com.shizhang.ledger.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# 未引用的调试日志/断言整段移除
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}

-dontwarn kotlinx.serialization.**
-dontwarn org.jetbrains.annotations.**
