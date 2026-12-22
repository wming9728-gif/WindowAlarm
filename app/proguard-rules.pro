# kotlinx.serialization Type-Safe Navigation 路由保留规则
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class cn.xmeverylucky.pane.**$$serializer { *; }
-keepclassmembers class cn.xmeverylucky.pane.** {
    *** Companion;
}
-keepclasseswithmembers class cn.xmeverylucky.pane.** {
    kotlinx.serialization.KSerializer serializer(...);
}
