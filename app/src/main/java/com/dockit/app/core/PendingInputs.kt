package com.dockit.app.core

import android.net.Uri

/** Archivos seleccionados en Recibidos que la siguiente herramienta debe abrir. */
class PendingInputs {
    private var merge: List<Uri> = emptyList()
    private var compress: Uri? = null
    private var split: Uri? = null
    private var word: Uri? = null

    @Synchronized
    fun setMerge(uris: List<Uri>) {
        merge = uris
    }

    @Synchronized
    fun takeMerge(): List<Uri> {
        val value = merge
        merge = emptyList()
        return value
    }

    @Synchronized
    fun setCompress(uri: Uri) {
        compress = uri
    }

    @Synchronized
    fun takeCompress(): Uri? {
        val value = compress
        compress = null
        return value
    }

    @Synchronized
    fun setSplit(uri: Uri) {
        split = uri
    }

    @Synchronized
    fun takeSplit(): Uri? {
        val value = split
        split = null
        return value
    }

    @Synchronized
    fun setWord(uri: Uri) {
        word = uri
    }

    @Synchronized
    fun takeWord(): Uri? {
        val value = word
        word = null
        return value
    }
}
