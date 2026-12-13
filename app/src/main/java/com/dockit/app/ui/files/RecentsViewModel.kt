package com.dockit.app.ui.files

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.dockit.app.DocKitApp
import kotlinx.coroutines.flow.StateFlow
import com.dockit.app.data.RecentFile

class RecentsViewModel(application: Application) : AndroidViewModel(application) {
    val recents: StateFlow<List<RecentFile>> =
        (application as DocKitApp).container.recents.files
}
