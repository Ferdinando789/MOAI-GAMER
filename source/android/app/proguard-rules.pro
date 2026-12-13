# El plugin.dex se compila contra estas clases con nombres JVM exactos.
-keep class com.infomak.moai.contract.** { *; }
-keep interface com.infomak.moai.contract.** { *; }

# El puente JNI original exige conservar el nombre de esta clase.
-keep class com.infomak.moai.games.ArcadeEmulatorManager { *; }
