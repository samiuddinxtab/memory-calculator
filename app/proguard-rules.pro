# Preserve readable crash stack traces with line numbers while masking original source filenames
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata and runtime annotations used by Room, Compose, and Coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep enum helpers used defensively (enumValues / valueOf)
-keepclassmembers enum com.example.domain.* {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Room database, entities, DAOs, and KSP-generated implementations
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class com.example.data.* { *; }
-keep @androidx.room.Dao interface com.example.data.* { *; }
-keep class com.example.data.*_Impl { *; }
-dontwarn androidx.room.paging.**

# Preferences DataStore
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.**

# ViewModel + SavedStateHandle factory construction
-keep class com.example.ui.CalculatorViewModel { *; }
-keep class com.example.ui.CalculatorViewModel$Factory { *; }

# Keep domain models clean for debugging and reflection-free safety
-keep class com.example.domain.HistoryEntry { *; }
-keep class com.example.domain.AppSettings { *; }

# Kotlin Coroutines
-dontwarn kotlinx.coroutines.**
