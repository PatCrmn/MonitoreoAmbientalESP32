# Monitoreo Ambiental ESP32 — Aplicación Android

Proyecto Android Studio desarrollado en Kotlin para visualizar mediciones ambientales desde Firebase Realtime Database.

## Funciones identificadas
- Visualización de temperatura y humedad.
- Visualización de CO₂ estimado y estado ambiental.
- Consulta de información en `monitoreo/actual` de Firebase Realtime Database.

## Abrir en Android Studio
1. Clonar o descargar el repositorio.
2. Abrir la carpeta en Android Studio.
3. Colocar la configuración del Firebase propio en `app/google-services.json` (no incluida por precaución).
4. Sincronizar Gradle y ejecutar.

## Alcance
Este repositorio contiene la aplicación Android. No incluye el firmware `.ino` del microcontrolador ni demuestra por sí solo autenticación, comunicación física o una compilación exitosa.

## Seguridad
No publicar claves privadas ni contraseñas. Revisar reglas de acceso de Firebase.
