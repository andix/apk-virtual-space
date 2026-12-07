# WorkManager/Room (dibawa play-services-ads): tanpa ini release crash saat dibuka
-keep class * extends androidx.room.RoomDatabase { <init>(); }
