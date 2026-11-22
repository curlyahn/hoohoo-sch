# kotlinx.serialization (캐시 파일 모델)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class com.yunhu.schedule.data.**$$serializer { *; }
-keepclassmembers class com.yunhu.schedule.data.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-keep class com.yunhu.schedule.data.Snapshot { *; }
-keep class com.yunhu.schedule.data.Course { *; }
-keep class com.yunhu.schedule.data.Assignment { *; }
-keep class com.yunhu.schedule.data.HomeItem { *; }
