package com.vault.feature.document.viewer

import android.graphics.Bitmap

/**
 * Memory references only, never a disk cache. UI-held images are not recycled while Compose draws.
 */
class PdfPageCache(private val budget: Int = 16 * 1024 * 1024) {
    init {
        PdfMemoryPressure.register(this)
    }

    private val entries = LinkedHashMap<String, Bitmap>(4, .75f, true)
    var bytes = 0
        private set

    @Synchronized fun get(key: String) = entries[key]

    @Synchronized
    fun put(key: String, bitmap: Bitmap) {
        entries.remove(key)?.let { bytes -= it.allocationByteCount }
        entries[key] = bitmap
        bytes += bitmap.allocationByteCount
        while (bytes > budget || entries.size > 3) {
            val first = entries.entries.first()
            bytes -= first.value.allocationByteCount
            entries.remove(first.key)
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
        bytes = 0
    }
}

object PdfMemoryPressure {
    private val caches =
        java.util.concurrent.CopyOnWriteArrayList<java.lang.ref.WeakReference<PdfPageCache>>()

    fun register(cache: PdfPageCache) {
        caches.removeAll { it.get() == null }
        caches += java.lang.ref.WeakReference(cache)
    }

    fun clear() {
        caches.forEach { it.get()?.clear() }
        caches.removeAll { it.get() == null }
    }
}
