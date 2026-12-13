# Simulador de DocKit en la PC

El emulador ya está creado con la app release **DocKit 1.0.0 universal** instalada (la arm64 de 35 MB es para teléfonos).

## Abrir

- Acceso directo en el escritorio: **DocKit - Simulador**
- O ejecuta: `D:\Dev\unir-pdf\Abrir_Simulador_DocKit.bat`

El script arranca el emulador si hace falta, espera a Android y abre DocKit.

## Cerrar

- `D:\Dev\unir-pdf\Cerrar_Simulador_DocKit.bat`
- O cierra la ventana del emulador con la X.

## Archivos de prueba dentro del emulador

En **Descargas/DocKit_Pruebas**:

| Archivo | Para probar |
| --- | --- |
| `uno.pdf` (2 páginas) | Unir con dos.pdf; prueba el asa de arrastre y Subir/Bajar |
| `dos.pdf` (3 páginas) | Unir con uno.pdf → 5 páginas |
| `doce.pdf` (12 páginas) | Separar en 2/3 partes, editar las páginas de cada una, o activar "Una página por archivo" |
| `documento.docx` | Word a PDF: títulos, listas, negritas, acentos, salto de página |
| `escaneado.pdf` (647 KB) | Comprimir: equilibrado vs máxima reducción |
| `protegido.pdf` | PDF con contraseña: debe mostrar un aviso amable |
| `LEEME.txt` | Resumen de estas pruebas |

En **Pictures/DocKit_Pruebas**:

- `foto1.jpg` (vertical)
- `foto2.jpg` (horizontal)
Están indexadas en la galería para "Fotos a PDF".

Los resultados se guardan en **Descargas/DocKit**.

## Probar el escáner

La cámara del emulador muestra una escena de prueba en movimiento, no una hoja real. Sirve para comprobar que la cámara abre, que el botón captura, que se puede añadir otra página, cambiar de filtro y guardar el PDF o las fotos. Para probar la detección y la captura automática de verdad, usa un teléfono con la app instalada y apunta a una hoja suelta.

1. En Inicio, toca **Escanear documento**.
2. Acepta el permiso de cámara.
3. Toca el botón blanco para capturar (en el emulador la detección puede no encontrar una hoja).
4. En **Ajustar bordes**, arrastra los cuatro puntos blancos si hace falta y toca **Listo**.
5. En **Revisar escaneo**, prueba **Añadir página**, los filtros y **Guardar PDF** o **Guardar fotos**.
6. El resultado se guarda en **Descargas/DocKit**.

## Probar Recibidos

1. Abre **Files** en el emulador, mantén pulsado un PDF de **Downloads/DocKit_Pruebas** y elige **Compartir → DocKit**.
2. La app abre **Recibidos** con el archivo copiado.
3. Selecciona uno o varios y prueba **Unir PDFs**, **Comprimir PDF** o **Separar PDF**.
4. También puedes abrir Recibidos desde el icono de bandeja de la cabecera de Inicio.

## Notas

- El emulador es Android 15 (Pixel 6, 1080×2400).
- Los archivos y la app se conservan al cerrar y volver a abrir el simulador.
- No uses "Wipe Data" en el emulador si quieres conservar las pruebas.
- WhatsApp no está instalado en el emulador: el botón mostrará un aviso. En un teléfono con WhatsApp abre la app directamente.
- "Guardar en…" abre el selector de Android; puedes guardar una copia en otra carpeta.
