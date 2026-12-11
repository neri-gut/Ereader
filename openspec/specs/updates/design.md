# Design — updates

`feature:updater` contiene la API de GitHub, descarga, política de versiones y validación del APK. La UI permanece en Ajustes.

El asset canónico es `openreader-release.apk`. GitHub debe exponer su digest SHA-256 en la API de releases. No se almacenan tokens: el repositorio es público.

`release.yml` firma `assembleRelease` con una clave proporcionada por secretos de Actions y verifica el resultado con `apksigner` antes de publicar. Los secretos requeridos son:

- `OPENREADER_KEYSTORE_BASE64`
- `OPENREADER_KEYSTORE_PASSWORD`
- `OPENREADER_KEY_ALIAS`
- `OPENREADER_KEY_PASSWORD`

Para actualizar una instalación existente sin pérdida de datos, esa clave debe ser la misma con la que se firmó dicha instalación. Cambiar de clave no es una migración soportada por Android y OpenReader la rechaza.
