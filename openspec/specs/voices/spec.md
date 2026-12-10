# voices

Catálogo para oír, no para leer.

## Requirements

### Requirement: Voces es un destino satélite

La pantalla Voces SHALL descargar, previsualizar, seleccionar y borrar voces. SHALL NOT embeber un lector.

#### Scenario: Elegir voz y volver
- **WHEN** el usuario selecciona una voz desde el transport del lector
- **THEN** llega a Voces
- **AND** al elegir voz activa puede volver al documento abierto sin reimportarlo

### Requirement: El transport no duplica el catálogo

El overlay TTS del lector SHALL enlazar a Voces. SHALL NOT listar el catálogo completo encima del texto.

#### Scenario: Cambiar voz
- **WHEN** el usuario pulsa el label de voz en el transport
- **THEN** navega a Voces

### Requirement: Importación y extracción confinadas

Los paquetes de voz SHALL usar identificadores y nombres ONNX sin separadores ni rutas relativas. Cada entrada TAR SHALL resolverse dentro del directorio de destino y las descargas SHALL mantener HTTPS, incluso tras redirecciones. Los temporales de importación SHALL eliminarse tanto al completar como al fallar.

#### Scenario: Archivo con ruta de escape
- **WHEN** una entrada apunta fuera del directorio de la voz
- **THEN** se rechaza sin escribir en esa ubicación

### Requirement: Voz activa reconocible

Voces SHALL mostrar la voz seleccionada en una superficie destacada y SHALL separar las opciones del catálogo con hairlines discretas.

#### Scenario: Catálogo con selección
- **WHEN** existe una voz activa
- **THEN** su nombre aparece como "Voz en uso" y puede localizarse en su grupo sin cambiar la selección
