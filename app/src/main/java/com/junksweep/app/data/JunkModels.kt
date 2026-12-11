package com.junksweep.app.data

enum class JunkCategory(
    val title: String,
    val description: String,
    val selectedByDefault: Boolean,
) {
    APP_LEFTOVERS("App leftovers", "Folders left behind by apps you uninstalled", true),
    EMPTY_FOLDERS("Empty folders", "Folders with nothing inside", true),
    TEMP_FILES("Temp & log files", "Thumbnail caches, .tmp and .log files", true),
    APK_FILES("APK installers", "Installer files. Only those in Download are pre-selected", true),
    WHATSAPP_MEDIA("WhatsApp media", "Received photos, videos, voice notes and statuses — review first", false),
    DUPLICATES("Duplicate files", "Extra copies of identical files (the oldest copy is always kept)", false),
    LARGE_FILES("Large files", "Files over 100 MB — review before deleting", false),
}

data class JunkItem(
    val path: String,
    val size: Long,
    val category: JunkCategory,
    val isDirectory: Boolean = false,
    val note: String? = null,
) {
    /** Unique per category, since the same file can show up in more than one category. */
    val id: String get() = "${category.name}:$path"
}

data class CleanResult(
    val freedBytes: Long,
    val deletedPaths: Set<String>,
    val failed: Int,
) {
    fun wasRemoved(path: String): Boolean =
        path in deletedPaths || deletedPaths.any { path.startsWith("$it/") }
}
