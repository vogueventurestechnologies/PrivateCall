# ProGuard rules for PrivateCall

# Keep Google libphonenumber metadata
-keep class com.google.i18n.phonenumbers.** { *; }
-keep class com.google.i18n.phonenumbers.data.** { *; }

# Keep model entities for serialization/deserialization
-keep class com.privatecall.app.domain.model.** { *; }

# Jetpack Compose rules
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
