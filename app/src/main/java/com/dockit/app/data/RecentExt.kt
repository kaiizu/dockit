package com.dockit.app.data

import android.net.Uri

fun RecentFile.toSavedFile(): SavedFile = SavedFile(
    uri = Uri.parse(uri),
    name = name,
    mime = mime,
    sizeBytes = sizeBytes,
    location = "",
)
