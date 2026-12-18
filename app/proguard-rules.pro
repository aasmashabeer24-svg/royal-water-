# Royal Water Sort - R8 rules
# Google Mobile Ads and AndroidX ship their own consumer rules, so very little is needed here.

# Keep line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# DataStore preferences (protobuf-lite) - safe keep
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
