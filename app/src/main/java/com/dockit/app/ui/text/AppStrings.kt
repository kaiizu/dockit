package com.dockit.app.ui.text

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/**
 * Traducciones de la interfaz. El español vive en el código y el inglés en este
 * mapa; el idioma se elige automáticamente según la configuración del sistema.
 */
object AppStrings {

    private val english = mapOf(
        // Comunes
        "Volver" to "Back",
        "Cerrar" to "Close",
        "Cancelar" to "Cancel",
        "Listo" to "Done",
        "Quitar" to "Remove",
        "Mover" to "Move",
        "Subir" to "Move up",
        "Bajar" to "Move down",
        "Añadir más" to "Add more",
        "Compartir" to "Share",
        "Abrir" to "Open",
        "Guardar PDF" to "Save PDF",
        "Guardar fotos" to "Save photos",
        "Recomendado" to "Recommended",
        "Nuevo" to "New",
        "Cerrar aviso" to "Dismiss",
        "Trabajando." to "Working.",
        "Puede tardar si son muchos archivos o son grandes." to "It may take a while if there are many or large files.",
        "Sin internet. Tus archivos no salen de tu teléfono." to "No internet. Your files never leave your phone.",
        "Volver al inicio" to "Back to home",
        "Archivo guardado" to "File saved",
        "No se pudo guardar el archivo" to "Couldn't save the file",
        "¡Listo!" to "Done!",
        "Tu documento está listo." to "Your document is ready.",
        "WhatsApp no está instalado en este teléfono." to "WhatsApp isn't installed on this phone.",
        "No hay una app para compartir." to "There's no app to share with.",
        "No hay una app para abrir este archivo." to "There's no app to open this file.",
        "Guardar en…" to "Save to…",
        "Compartir %s" to "Share %s",

        // Inicio
        "¿Qué quieres hacer?" to "What do you want to do?",
        "Herramientas simples para tus documentos. Todo se queda en tu teléfono." to "Simple document tools. Everything stays on your phone.",
        "Unir PDF" to "Merge PDF",
        "Junta varios archivos en uno solo." to "Combine multiple files into one.",
        "Separar PDF" to "Split PDF",
        "Divide un PDF en páginas." to "Split a PDF into pages.",
        "Fotos a PDF" to "Photos to PDF",
        "Tus fotos, en un PDF." to "Your photos, in one PDF.",
        "Word a PDF" to "Word to PDF",
        "Tu Word, en PDF." to "Your Word file, as a PDF.",
        "Comprimir PDF" to "Compress PDF",
        "Reduce el peso del archivo." to "Reduce the file size.",
        "Escanear documento" to "Scan document",
        "Detecta, recorta y mejora con la cámara." to "Detect, crop, and enhance with the camera.",
        "Recibidos" to "Inbox",
        "1 archivo esperando una acción" to "1 file waiting for an action",
        "%d archivos esperando una acción" to "%d files waiting for an action",
        "Recientes" to "Recent",
        "Ver todo" to "View all",

        // Recibidos
        "Archivos que compartiste o abriste con DocKit. Elige qué hacer." to "Files you shared or opened with DocKit. Choose what to do.",
        "Comparte un PDF o Word con DocKit desde WhatsApp." to "Share a PDF or Word with DocKit from WhatsApp.",
        "Marca un PDF o un Word. Para unir, elige al menos 2 PDFs." to "Select a PDF or Word. To merge, choose at least 2 PDFs.",
        "Añadir archivos" to "Add files",
        "Elige una acción" to "Choose an action",
        "PDF o Word desde WhatsApp, Descargas o cualquier app." to "PDF or Word from WhatsApp, Downloads, or any app.",
        "Desde WhatsApp también puedes compartir un documento con DocKit; aparecerá aquí." to "You can also share a document with DocKit from WhatsApp; it will appear here.",
        "Archivos recibidos" to "Received files",
        "1 archivo" to "1 file",
        "%d archivos" to "%d files",
        "Vaciar recibidos" to "Clear inbox",
        "Otras acciones" to "Other actions",
        "Los archivos se guardan en DocKit hasta que los borres. Elige la acción con la selección de arriba." to "Files stay in DocKit until you delete them. Choose an action for the selected files.",
        "¿Vaciar Recibidos?" to "Clear inbox?",
        "Se eliminarán las copias guardadas en DocKit." to "The copies stored in DocKit will be deleted.",
        "Vaciar" to "Clear",
        "Quitar de Recibidos" to "Remove from inbox",
        "Unir %d PDFs" to "Merge %d PDFs",
        "No pudimos leer esos archivos. Deben ser PDF o Word." to "We couldn't read those files. They must be PDF or Word.",

        // Archivos recientes
        "Tus archivos, siempre a mano." to "Your files, always at hand.",
        "Aquí verás tus archivos" to "Your files will appear here",
        "Cuando crees un PDF, aparecerá en esta lista." to "When you create a PDF, it will appear in this list.",
        "Crear mi primer PDF" to "Create my first PDF",

        // Unir
        "Elige dos o más archivos PDF. Puedes cambiar el orden." to "Choose two or more PDFs. You can change the order.",
        "Elige al menos 2 archivos PDF." to "Choose at least 2 PDF files.",
        "Unir PDFs" to "Merge PDFs",
        "Elegir PDFs" to "Choose PDFs",
        "Puedes elegir varios a la vez." to "You can choose several at once.",
        "Arrastra el asa de la izquierda o usa Subir y Bajar. Se unen en el orden de la lista." to "Drag the handle on the left or use Move up and Move down. Files are merged in list order.",
        "Tus archivos PDF" to "Your PDF files",
        "%d elegidos" to "%d selected",
        "Leyendo archivos." to "Reading files.",
        "Uniendo PDFs." to "Merging PDFs.",
        "%d archivos · %d páginas" to "%d files · %d pages",
        "Arrastrar para reordenar" to "Drag to reorder",
        "%d · %s · %d páginas" to "%d · %s · %d pages",
        "Mover arriba" to "Move up",
        "Mover abajo" to "Move down",

        // Separar
        "Elige un PDF y reparte sus páginas como quieras." to "Choose a PDF and split its pages however you like.",
        "Elige un PDF para empezar." to "Choose a PDF to start.",
        "Revisa las páginas marcadas." to "Check the selected pages.",
        "Hay páginas repetidas entre partes." to "Some pages appear in more than one part.",
        "Separar en %d PDF" to "Split into %d PDFs",
        "Guardar páginas" to "Save pages",
        "Separar en %d partes" to "Split into %d parts",
        "Elegir un PDF" to "Choose a PDF",
        "Toca para buscar en tu teléfono." to "Tap to browse your phone.",
        "Una página por archivo" to "One page per file",
        "Crea un PDF por cada página." to "Create one PDF per page.",
        "Este PDF tiene 1 página. Se guardará un PDF." to "This PDF has 1 page. One PDF will be saved.",
        "Se creará un ZIP con %d PDF, uno por página. El PDF original no se modifica." to "A ZIP with %d PDFs will be created, one per page. The original PDF is not modified.",
        "¿En cuántas partes?" to "How many parts?",
        "Repartir automáticamente" to "Split automatically",
        "Se guardará un PDF con las páginas que elijas." to "A PDF with the pages you select will be saved.",
        "Quedan fuera las páginas %s. Se guardarán solo las que elegiste." to "Pages %s are left out. Only the selected pages will be saved.",
        "El PDF original no se modifica. Si hay más de una parte, se guardan en un ZIP." to "The original PDF is not modified. If there is more than one part, they are saved in a ZIP.",
        "Leyendo el PDF." to "Reading the PDF.",
        "1 parte" to "1 part",
        "%d partes" to "%d parts",
        "Puedes elegir un rango de páginas." to "You can select a page range.",
        "Toca + o - para cambiar el número." to "Tap + or - to change the number.",
        "Quitar una parte" to "Remove a part",
        "Añadir una parte" to "Add a part",
        "Parte %d" to "Part %d",
        "1 página" to "1 page",
        "%d páginas" to "%d pages",
        "Sin páginas" to "No pages",
        "Páginas" to "Pages",
        "Ej. 1-6" to "e.g. 1-6",
        "Separando el PDF." to "Splitting the PDF.",
        "Creando un PDF por página." to "Creating one PDF per page.",
        "Creando las partes." to "Creating the parts.",
        "Escribe al menos una página." to "Enter at least one page.",
        "La página %d aparece en más de una parte. Cada página puede estar en una sola parte." to "Page %d appears in more than one part. Each page can be in only one part.",
        "Las páginas %s aparecen en más de una parte. Cada página puede estar en una sola parte." to "Pages %s appear in more than one part. Each page can be in only one part.",
        "Páginas %s · %d páginas" to "Pages %s · %d pages",
        "%d partes · %d páginas" to "%d parts · %d pages",

        // Comprimir
        "Reduce el peso para compartirlo más rápido." to "Reduce the size to share it faster.",
        "Nivel de compresión" to "Compression level",
        "Equilibrado" to "Balanced",
        "Mantiene el texto nítido y reduce las imágenes." to "Keeps text sharp and reduces images.",
        "Máxima reducción" to "Maximum reduction",
        "Convierte las páginas en imagen. No podrás copiar ni buscar el texto." to "Converts pages to images. You won't be able to copy or search text.",
        "El PDF original no se modifica. Guardamos una copia nueva." to "The original PDF is not modified. We save a new copy.",
        "Comprimiendo PDF." to "Compressing PDF.",
        "Optimizando páginas." to "Optimizing pages.",
        "Reduciendo imágenes." to "Reducing images.",
        "Ahorraste %d%% · de %s a %s" to "You saved %d%% · from %s to %s",
        "Reducción %d%% · de %s a %s" to "Reduction %d%% · from %s to %s",
        "No pudimos reducirlo más. Guardamos una copia del original." to "We couldn't reduce it further. We saved a copy of the original.",

        // Fotos
        "Elige fotos o toma una nueva. Cada una será una página." to "Choose photos or take a new one. Each one will be a page.",
        "Elige al menos una foto." to "Choose at least one photo.",
        "Crear PDF" to "Create PDF",
        "Crear PDF con 1 foto" to "Create PDF with 1 photo",
        "Crear PDF con %d fotos" to "Create PDF with %d photos",
        "Añadir fotos" to "Add photos",
        "Elige de la galería. Hasta 50 a la vez." to "Choose from the gallery. Up to 50 at a time.",
        "Tomar foto" to "Take photo",
        "Tus fotos" to "Your photos",
        "%d en total" to "%d total",
        "Elegir más" to "Choose more",
        "Cada foto será una página. Se ajustan solas y conservan su orientación." to "Each photo becomes a page. They adjust automatically and keep their orientation.",
        "Foto %d" to "Photo %d",
        "Se ajustará a una página" to "It will fit one page",
        "No encontramos una app de cámara." to "We couldn't find a camera app.",
        "No pudimos abrir la cámara." to "We couldn't open the camera.",
        "Creando tu PDF." to "Creating your PDF.",
        "Añadiendo fotos." to "Adding photos.",
        "1 foto · A4" to "1 photo · A4",
        "%d fotos · A4" to "%d photos · A4",
        "1 foto" to "1 photo",
        "%d fotos" to "%d photos",

        // Word
        "Convierte tu documento de Word a PDF sin internet." to "Convert your Word document to PDF offline.",
        "Elige un documento de Word." to "Choose a Word document.",
        "Convertir a PDF" to "Convert to PDF",
        "Elegir un documento de Word" to "Choose a Word document",
        "Solo documentos .docx. Los .doc antiguos no funcionan." to "Only .docx files. Older .doc files don't work.",
        "Revisando el documento." to "Checking the document.",
        "Las tablas y las imágenes pueden verse mal o no aparecer en el PDF." to "Tables and images may look wrong or not appear in the PDF.",
        "No pudimos leer ese Word." to "We couldn't read that Word file.",
        "Convirtiendo tu Word." to "Converting your Word file.",
        "1 página · formato básico" to "1 page · basic layout",
        "%d páginas · formato básico" to "%d pages · basic layout",

        // Escáner
        "Sin cámara no podemos escanear." to "Without a camera, we can't scan.",
        "Activa la cámara" to "Enable camera",
        "Usamos la cámara solo mientras escaneas. Todo se procesa en tu teléfono." to "We use the camera only while you scan. Everything is processed on your phone.",
        "Permitir cámara" to "Allow camera",
        "Abrir ajustes de la app" to "Open app settings",
        "Cerrar escáner" to "Close scanner",
        "Escanear" to "Scan",
        "Apagar flash" to "Turn flash off",
        "Encender flash" to "Turn flash on",
        "Capturando." to "Capturing.",
        "Documento detectado" to "Document detected",
        "Apunta al documento" to "Point at the document",
        "Coloca el documento sobre una superficie oscura." to "Place the document on a dark surface.",
        "Última página escaneada" to "Last scanned page",
        "Añadir otra página" to "Add another page",
        "Revisar escaneo" to "Review scan",
        "Descartar escaneo" to "Discard scan",
        "Filtro" to "Filter",
        "Aplicando." to "Applying.",
        "Vista previa del filtro. Se aplica a todas las páginas al guardar." to "Filter preview. It applies to all pages when you save.",
        "¿Descartar este escaneo?" to "Discard this scan?",
        "Se eliminarán las páginas que escaneaste." to "The pages you scanned will be deleted.",
        "Descartar" to "Discard",
        "Añadir página" to "Add page",
        "Página %d" to "Page %d",
        "Eliminar página %d" to "Remove page %d",
        "Página %d de %d" to "Page %d of %d",
        "Cerrar vista previa" to "Close preview",
        "Toca para restablecer" to "Tap to reset",
        "Pellizca o toca dos veces para acercar" to "Pinch or double-tap to zoom",
        "Ajustar bordes" to "Adjust edges",
        "Arrastra las esquinas hasta el borde del documento." to "Drag the corners to the document edges.",
        "Reiniciar bordes" to "Reset edges",
        "Documento capturado" to "Document captured",
        "No se detectó el borde. Coloca las esquinas a mano." to "No edge detected. Place the corners manually.",
        "Marca las cuatro esquinas sin cruzar los lados." to "Mark all four corners without crossing the sides.",
        "Preparando página." to "Preparing page.",
        "¿Repetir la captura?" to "Retake the photo?",
        "Se perderán los ajustes de bordes de esta página." to "The edge adjustments for this page will be lost.",
        "Repetir" to "Retake",
        "Puedes escanear hasta %d páginas por documento." to "You can scan up to %d pages per document.",
        "Mueve las esquinas hasta que el documento quede bien marcado." to "Move the corners until the document is well marked.",
        "Creando el PDF." to "Creating the PDF.",
        "Guardando las fotos." to "Saving the photos.",
        "1 página · PDF" to "1 page · PDF",
        "%d páginas · PDF" to "%d pages · PDF",
        "1 página · PDF individuales" to "1 page · individual PDFs",
        "%d páginas · PDF individuales" to "%d pages · individual PDFs",
        "Repetir captura" to "Retake photo",
        "No pudimos abrir la cámara. Revisa los permisos." to "We couldn't open the camera. Check permissions.",
        "La cámara todavía se está preparando." to "The camera is still getting ready.",
        "No pudimos tomar la foto. Inténtalo de nuevo." to "We couldn't take the photo. Try again.",
        "Gris" to "Gray",
        "B&N" to "B&W",

        // Fechas
        "Hace un momento" to "Just now",
        "Hace %d min" to "%d min ago",
        "Hoy, %s" to "Today, %s",
        "Ayer, %s" to "Yesterday, %s",
        "Hace %d días" to "%d days ago",
        "Documento" to "Document",

        // Errores
        "No pudimos abrir este archivo." to "We couldn't open this file.",
        "Este PDF tiene contraseña. Quítala y vuelve a intentarlo." to "This PDF is password-protected. Remove the password and try again.",
        "No pudimos leer este PDF. Puede estar dañado." to "We couldn't read this PDF. It may be damaged.",
        "Ese archivo no parece un Word (.docx)." to "That file doesn't look like a Word (.docx) file.",
        "Solo podemos leer archivos .docx." to "We can only read .docx files.",
        "Elige al menos dos PDF." to "Choose at least two PDFs.",
        "No se pudieron leer los PDF que elegiste." to "We couldn't read the selected PDFs.",
        "Ese PDF no tiene páginas." to "That PDF has no pages.",
        "No hay ninguna parte para crear." to "There are no parts to create.",
        "La parte %s no tiene páginas." to "Part %s has no pages.",
        "La página %d no existe en este PDF." to "Page %d doesn't exist in this PDF.",
        "No pudimos abrir una de las fotos." to "We couldn't open one of the photos.",
        "No pudimos leer una de las fotos." to "We couldn't read one of the photos.",
        "Ese Word no tiene texto que podamos convertir." to "That Word file has no text we can convert.",
        "Ese Word es demasiado grande para convertirlo." to "That Word file is too large to convert.",
        "No pudimos leer este Word. Puede estar dañado o protegido." to "We couldn't read this Word file. It may be damaged or protected.",
        "No hay páginas para guardar." to "There are no pages to save.",
        "No pudimos recortar el documento." to "We couldn't crop the document.",
        "No pudimos mejorar la imagen." to "We couldn't enhance the image.",
        "No pudimos guardar la imagen." to "We couldn't save the image.",
        "No pudimos leer una página escaneada." to "We couldn't read a scanned page.",
        "Escribe las páginas que quieres, por ejemplo 1-3, 5." to "Enter the pages you want, for example 1-3, 5.",
        "El rango %s no es válido." to "The range %s is not valid.",
        "El rango %s no existe en este PDF (tiene %d páginas)." to "The range %s doesn't exist in this PDF (it has %d pages).",
        "El número %s no es válido." to "The number %s is not valid.",
        "La página %d no existe en este PDF (tiene %d páginas)." to "Page %d doesn't exist in this PDF (it has %d pages).",
        "Algo salió mal. Inténtalo de nuevo." to "Something went wrong. Try again.",
        "El archivo es demasiado grande para este teléfono. Prueba con uno más pequeño." to "The file is too large for this phone. Try a smaller one.",
        "No tenemos permiso para abrir ese archivo. Vuelve a elegirlo." to "We don't have permission to open that file. Choose it again.",
        "No pudimos leer o guardar el archivo. Revisa el espacio libre e inténtalo de nuevo." to "We couldn't read or save the file. Check free space and try again.",
        "No pudimos abrir ese archivo. Prueba a compartirlo como PDF o Word." to "We couldn't open that file. Try sharing it as a PDF or Word.",
    )

    fun isEnglish(context: Context): Boolean =
        context.resources.configuration.locales[0].language == "en"

    fun translate(context: Context, spanish: String): String =
        if (isEnglish(context)) english[spanish] ?: spanish else spanish

    fun format(context: Context, spanish: String, vararg args: Any): String =
        String.format(translate(context, spanish), *args)
}

@Composable
fun tr(spanish: String): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(configuration, spanish) {
        AppStrings.translate(context, spanish)
    }
}

@Composable
fun tr(spanish: String, vararg args: Any): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(configuration, spanish, args.contentHashCode()) {
        AppStrings.format(context, spanish, *args)
    }
}
