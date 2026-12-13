package com.dockit.app.core

import com.dockit.app.data.LocalizedText
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import java.io.IOException

class ToolException(
    val spanish: String,
    val args: List<Any> = emptyList(),
) : Exception(spanish)

fun friendlyError(t: Throwable): LocalizedText = when (t) {
    is ToolException -> LocalizedText(t.spanish, t.args)
    is InvalidPasswordException ->
        LocalizedText("Este PDF tiene contraseña. Quítala y vuelve a intentarlo.")
    is OutOfMemoryError ->
        LocalizedText("El archivo es demasiado grande para este teléfono. Prueba con uno más pequeño.")
    is SecurityException ->
        LocalizedText("No tenemos permiso para abrir ese archivo. Vuelve a elegirlo.")
    is IOException ->
        LocalizedText("No pudimos leer o guardar el archivo. Revisa el espacio libre e inténtalo de nuevo.")
    else -> LocalizedText("Algo salió mal. Inténtalo de nuevo.")
}
