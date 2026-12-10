# library

Puerta de entrada al libro, no un explorador de archivos.

## Requirements

### Requirement: Abrir es la acción primaria

Tocar una portada SHALL abrir el lector en modo texto.

#### Scenario: Tap en tarjeta
- **WHEN** el usuario toca la portada o el título
- **THEN** se llama a abrir documento y la app navega al lector de texto

### Requirement: Importar no tapa la parrilla

El FAB SHALL ofrecer un PDF, varios PDF o carpeta. SHALL usar icono, no solo "+".

#### Scenario: Añadir
- **WHEN** el usuario pulsa el FAB
- **THEN** ve las tres acciones SAF existentes

### Requirement: Progreso visible sin ruido

Cada tarjeta SHALL mostrar avance si hay `totalParagraphs > 0`. El vacío SHALL ser una sola frase, no un tutorial de tres párrafos.

#### Scenario: Vacío
- **WHEN** no hay documentos
- **THEN** el mensaje cabe en dos líneas y señala el FAB

### Requirement: Quitar un documento elimina sus datos derivados

Quitar un documento SHALL eliminar su progreso, texto extraído, portada y copia PDF temporal, y SHALL liberar el permiso persistido específico de ese documento cuando exista. La operación SHALL NOT borrar el PDF original del proveedor.

#### Scenario: Quitar de la biblioteca
- **WHEN** el usuario confirma quitar un documento
- **THEN** dejan de conservarse sus datos locales derivados y el archivo original permanece intacto

### Requirement: Biblioteca no rediseña el lector

Los filtros Todos / Recientes / Favoritos y la búsqueda SHALL permanecer. Este ciclo no cambia el modelo `LibraryDocument`.

### Requirement: Carátulas sobrias y acciones alcanzables

Las acciones sobre carátulas SHALL usar iconos Material con área táctil mínima de 48dp. Un documento sin imagen SHALL usar un placeholder neutro del tema, no un degradado con color derivado del nombre.

#### Scenario: Documento sin portada
- **WHEN** no se puede obtener una imagen del PDF
- **THEN** se muestran iniciales sobre `surfaceVariant` sin colores arbitrarios

#### Scenario: Progreso y texto consistentes
- **WHEN** se muestra una tarjeta
- **THEN** el título elimina solo la extensión final `.pdf`, reserva dos líneas y el porcentaje queda limitado al rango válido
