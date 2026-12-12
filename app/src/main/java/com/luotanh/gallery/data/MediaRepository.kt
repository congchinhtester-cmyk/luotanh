package com.luotanh.gallery.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

data class Photo(
    val id: Long,
    val uri: Uri,
    val name: String,
    val dateMillis: Long,
    val size: Long,
    val width: Int,
    val height: Int,
)

object MediaRepository {

    fun loadPhotos(context: Context): List<Photo> {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
        )
        val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        val result = ArrayList<Photo>()
        try {
            context.contentResolver.query(collection, projection, null, null, sort)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val takenCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val taken = if (c.isNull(takenCol)) 0L else c.getLong(takenCol)
                    val added = if (c.isNull(addedCol)) 0L else c.getLong(addedCol) * 1000L
                    result.add(
                        Photo(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            name = c.getString(nameCol) ?: "Ảnh",
                            dateMillis = if (taken > 0) taken else added,
                            size = if (c.isNull(sizeCol)) 0L else c.getLong(sizeCol),
                            width = if (c.isNull(wCol)) 0 else c.getInt(wCol),
                            height = if (c.isNull(hCol)) 0 else c.getInt(hCol),
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        }
        return result
    }
}

/** Lưu danh sách ID ảnh trong thùng rác / đã giữ (giữ đúng thứ tự). */
class IdStore(context: Context) {
    private val prefs = context.getSharedPreferences("luot_anh", Context.MODE_PRIVATE)

    fun read(key: String): LinkedHashSet<Long> {
        val raw = prefs.getString(key, "") ?: ""
        val set = LinkedHashSet<Long>()
        raw.split(',').forEach { s -> s.toLongOrNull()?.let { set.add(it) } }
        return set
    }

    fun write(key: String, ids: Collection<Long>) {
        prefs.edit().putString(key, ids.joinToString(",")).apply()
    }

    companion object {
        const val TRASH = "trash"
        const val KEPT = "kept"
    }
}
