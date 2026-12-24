# Aturan R8 khusus Byremote (tanpa obfuscation agresif; lihat PRD §11).
# protobuf-lite membaca field pesan lewat refleksi untuk parse/serialisasi.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontobfuscate
