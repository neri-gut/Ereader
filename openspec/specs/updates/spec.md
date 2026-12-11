# updates

Actualizaciones desde las releases públicas de `neri-gut/Ereader`, sin cuentas ni telemetría.

## Requirements

### Requirement: Comprobación automática no invasiva

OpenReader SHALL consultar la release estable más reciente al iniciar la app y SHALL permitir repetir la consulta desde Ajustes. Una red ausente SHALL NOT impedir leer ni importar documentos.

#### Scenario: Release disponible
- **WHEN** la versión semántica de la release es posterior a la instalada
- **THEN** Ajustes identifica la versión y ofrece descargarla

### Requirement: Descarga verificable

La descarga SHALL usar el asset `openreader-release.apk` del repositorio oficial, HTTPS tras cualquier redirección, tamaño declarado y SHA-256. Un asset sin hash válido o con contenido distinto SHALL rechazarse y eliminarse de forma temporal.

#### Scenario: Contenido alterado
- **WHEN** el hash o tamaño no coincide
- **THEN** el APK no queda disponible para instalación

### Requirement: Instalación conserva los datos

Antes de abrir el instalador, OpenReader SHALL comprobar que el paquete sea `org.openreader.app`, que `versionCode` aumente y que el certificado coincida con la instalación actual. La app SHALL NOT desinstalar, borrar datos ni rebajar la versión para completar una actualización.

#### Scenario: Firma distinta
- **WHEN** el APK no usa el certificado de la instalación actual
- **THEN** se rechaza sin borrar ni cambiar los datos existentes

#### Scenario: Confirmación del sistema
- **WHEN** el APK supera todas las validaciones
- **THEN** Android muestra su instalador y el usuario decide si continúa

### Requirement: Exposición mínima del APK

El APK SHALL permanecer en almacenamiento privado de caché. Un `FileProvider` no exportado SHALL compartir solo el archivo dentro de `updates/` y solo mediante un permiso URI temporal de lectura para el instalador del sistema.
