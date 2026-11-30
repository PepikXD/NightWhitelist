# Add project specific ProGuard rules here.
# Keep BroadcastReceiver, Service, and Activity referenced in AndroidManifest.xml
-keep class com.personal.nightwhitelist.receiver.CallReceiver { *; }
-keep class com.personal.nightwhitelist.audio.FallbackRingerService { *; }
-keep class com.personal.nightwhitelist.MainActivity { *; }
