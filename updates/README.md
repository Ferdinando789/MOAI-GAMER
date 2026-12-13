# Actualizaciones de MOAI GAMER

[latest.json](latest.json) identifica la APK ligera del canal ARM32. [latest-arm64.json](latest-arm64.json) identifica la variante ARM64 desde la v0.1.113. La aplicación verifica la versión, la compatibilidad del dispositivo, el tamaño, SHA-256, el paquete Android y la firma antes de ofrecer la instalación.

La transición desde la v0.1.109 requiere instalar manualmente la APK vigente. Las versiones posteriores se buscan y descargan automáticamente cuando la opción está activa. Android solicita confirmación para instalar.

Publicar metadatos únicamente para una APK ligera disponible en GitHub Releases, firmada con el mismo certificado y con código de versión creciente.

En ARM64 se usa ARM64.apk. En ARM32 el sufijo FULL.apk se mantiene por compatibilidad con los clientes 0.1.110 y 0.1.111. Desde 0.1.112 el núcleo Flycast se descarga a petición, independientemente del canal.
