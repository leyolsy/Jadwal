# Glance resolves the widget class through the receiver in R8 full mode.
-keep class com.example.jadwal.widget.JadwalGlanceWidget { *; }

# Receivers are instantiated by the system from the manifest; R8 cannot see those calls.
-keep class com.example.jadwal.widget.JadwalWidgetReceiver { *; }
-keep class com.example.jadwal.widget.MidnightReceiver { *; }
-keep class com.example.jadwal.notifications.PeriodAlarmReceiver { *; }
-keep class com.example.jadwal.notifications.BootReceiver { *; }
-keep class com.example.jadwal.notifications.TimeChangeReceiver { *; }
-keep class com.example.jadwal.notifications.ExactAlarmStateReceiver { *; }
