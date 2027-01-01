# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified in the Android SDK.

# Keep generic signatures, annotations, and inner/enclosing class metadata for reflection & Firebase
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Keep POJO data models used for SQLite & Firestore sync mapping
-keep class com.unilife.app.model.** { *; }

# Keep reminder receiver and snooze picker invoked via AlarmManager / PendingIntent
-keep class com.unilife.app.reminder.** { *; }

# Keep XML android:onClick handlers inside Activities
-keepclassmembers class * extends android.app.Activity {
    public void *(android.view.View);
}
