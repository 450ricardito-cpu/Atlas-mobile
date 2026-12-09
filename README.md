# ATLAS Mobile (Android) — Rojas Corporation

Aplicación nativa Android en Kotlin para integrar **ATLAS** al teléfono:

- **Voz en español (`AtlasVoiceAssistant.kt`):** Al escuchar **"ATLAS"**, responde **"Sí, dígame"** y ejecuta búsquedas de archivos o respaldos.
- **Lector de Grupos de WhatsApp (`AtlasNotificationService.kt`):** Registra en SQLite local (`atlas_mobile.db`) los mensajes entrantes por grupo, remitente y fecha.
- **Organizador y Buscador de Reportes/Imágenes/Videos (`AtlasMediaManager.kt`):** Escanea `WhatsApp/Media`, `Download` y `DCIM/Camera` para encontrar cualquier archivo por nombre, grupo o fecha.
- **Respaldo en Rojas Corporation + Limpieza (> 6 meses):** Sube copias de seguridad al Centro de Datos de Rojas Corporation antes de liberar archivos con más de 180 días.

## Cómo compilar el APK en Android Studio
1. Abre **Android Studio** -> **Open** -> selecciona esta carpeta `atlas_mobile_android`.
2. Espera a que Gradle sincronice las dependencias.
3. Conecta tu celular por USB (con Depuración USB activa) o ve a **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. En la app, pulsa **1. Activar Permisos** para habilitar micrófono, acceso a archivos y lectura de notificaciones de WhatsApp.
