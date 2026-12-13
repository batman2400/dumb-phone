# Preserve stack trace line numbers and source filenames for Play Console crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep WorkManager CoroutineWorker subclasses instantiated via reflection
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Manifest-registered service and receiver explicitly
-keep class com.example.dumbphone.service.LockGuardService
-keep class com.example.dumbphone.service.BootReceiver

# Preserve enum valueOf/values used by DataStore string serialization
-keepclassmembers enum com.example.dumbphone.data.preferences.* {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
