# Hirz release rules. Compose and AndroidX ship their own consumer rules.
-keep class com.deeper.hirz.MainActivity { *; }
# Crash reports are read by a person: keep real names and line numbers in them.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
