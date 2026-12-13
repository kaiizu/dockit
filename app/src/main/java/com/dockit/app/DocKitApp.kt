package com.dockit.app

import android.app.Application
import android.content.Context
import com.dockit.app.core.FileStore
import com.dockit.app.core.IncomingStore
import com.dockit.app.core.PendingInputs
import com.dockit.app.core.TempFiles
import com.dockit.app.data.RecentStore
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class DocKitApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
        runCatching { org.opencv.android.OpenCVLoader.initLocal() }
        container = AppContainer(this)
        container.temp.clearOld()
    }
}

class AppContainer(context: Context) {
    val files = FileStore(context)
    val recents = RecentStore(context)
    val temp = TempFiles(context)
    val incoming = IncomingStore(context)
    val pending = PendingInputs()
}
