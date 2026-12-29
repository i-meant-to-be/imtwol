# Keep kotlinx.serialization entry points and enum lookup methods for :data local snapshot and backup storage
# while allowing R8 to obfuscate class names (JSON keys and enum names are preserved independently).
-keepclassmembers,allowobfuscation class com.imeanttobe.wol.data.local.**$$serializer {
    *;
}
-keepclassmembers,allowobfuscation class com.imeanttobe.wol.data.local.** {
    *** Companion;
}
-keepclassmembers,allowobfuscation class com.imeanttobe.wol.data.local.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers,allowobfuscation enum com.imeanttobe.wol.data.local.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepclassmembers,allowobfuscation class com.imeanttobe.wol.data.backup.**$$serializer {
    *;
}
-keepclassmembers,allowobfuscation class com.imeanttobe.wol.data.backup.** {
    *** Companion;
}
-keepclassmembers,allowobfuscation class com.imeanttobe.wol.data.backup.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
