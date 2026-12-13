package com.dockit.app.core

import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import java.io.IOException

class ToolException(message: String) : Exception(message)

fun friendlyError(t: Throwable): String = when (t) {
    is ToolException -> t.message ?: FALLBACK
    is InvalidPasswordException -> "Este PDF tiene contraseña. Quítala y vuelve a intentarlo."
    is OutOfMemoryError -> "El archivo es demasiado grande para este teléfono. Prueba con uno más pequeño."
    is SecurityException -> "No tenemos permiso para abrir ese archivo. Vuelve a elegirlo."
    is IOException -> "No pudimos leer o guardar el archivo. Revisa el espacio libre e inténtalo de nuevo."
    else -> FALLBACK
}

private const val FALLBACK = "Algo salió mal. Inténtalo de nuevo."
