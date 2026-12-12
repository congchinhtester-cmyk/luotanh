package com.luotanh.gallery

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.IntentSender
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luotanh.gallery.data.IdStore
import com.luotanh.gallery.data.MediaRepository
import com.luotanh.gallery.data.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Hướng lướt: -1 = trái (xóa), 1 = phải (giữ) */
data class UndoEnter(val id: Long, val fromLeft: Boolean)

class GalleryViewModel(app: Application) : AndroidViewModel(app) {

    private val store = IdStore(app)
    private val trashIds = store.read(IdStore.TRASH)
    private val keptIds = store.read(IdStore.KEPT)
    private var allPhotos: List<Photo> = emptyList()
    private val history = ArrayDeque<Pair<Photo, Boolean>>() // (ảnh, đã xóa?)
    private var loadJob: Job? = null

    var loading by mutableStateOf(true)
        private set
    var loadedOnce by mutableStateOf(false)
        private set
    val deck = mutableStateListOf<Photo>()
    val trash = mutableStateListOf<Photo>()
    var keptCount by mutableIntStateOf(0)
        private set
    var totalCount by mutableIntStateOf(0)
        private set
    var undoCount by mutableIntStateOf(0)
        private set

    /** Yêu cầu thẻ trên cùng bay ra (từ nút bấm hoặc trình xem ảnh). */
    var pendingSwipe by mutableStateOf<Int?>(null)
    var undoEnter by mutableStateOf<UndoEnter?>(null)

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (!loadedOnce) loading = true
            val photos = withContext(Dispatchers.IO) { MediaRepository.loadPhotos(getApplication()) }
            allPhotos = photos
            val existing = photos.mapTo(HashSet()) { it.id }
            // Bỏ các ID không còn tồn tại
            if (trashIds.retainAll(existing)) store.write(IdStore.TRASH, trashIds)
            if (keptIds.retainAll(existing)) store.write(IdStore.KEPT, keptIds)
            history.removeAll { it.first.id !in existing }
            undoCount = history.size
            rebuild()
            loading = false
            loadedOnce = true
        }
    }

    private fun rebuild() {
        val byId = allPhotos.associateBy { it.id }
        val newDeck = allPhotos.filter { it.id !in trashIds && it.id !in keptIds }
        if (deck.map { it.id } != newDeck.map { it.id }) {
            deck.clear(); deck.addAll(newDeck)
        }
        val newTrash = trashIds.toList().asReversed().mapNotNull { byId[it] }
        if (trash.map { it.id } != newTrash.map { it.id }) {
            trash.clear(); trash.addAll(newTrash)
        }
        keptCount = keptIds.size
        totalCount = allPhotos.size
    }

    fun requestSwipe(dir: Int) {
        if (pendingSwipe == null && deck.isNotEmpty()) pendingSwipe = dir
    }

    fun swipe(photo: Photo, delete: Boolean) {
        pendingSwipe = null
        if (!deck.remove(photo)) return
        if (delete) {
            trashIds.add(photo.id)
            trash.add(0, photo)
            store.write(IdStore.TRASH, trashIds)
        } else {
            keptIds.add(photo.id)
            store.write(IdStore.KEPT, keptIds)
            keptCount = keptIds.size
        }
        history.addLast(photo to delete)
        if (history.size > 100) history.removeFirst()
        undoCount = history.size
    }

    fun undo() {
        if (pendingSwipe != null) return
        val (photo, deleted) = history.removeLastOrNull() ?: return
        undoCount = history.size
        if (deleted) {
            trashIds.remove(photo.id)
            trash.removeAll { it.id == photo.id }
            store.write(IdStore.TRASH, trashIds)
        } else {
            keptIds.remove(photo.id)
            store.write(IdStore.KEPT, keptIds)
            keptCount = keptIds.size
        }
        undoEnter = UndoEnter(photo.id, fromLeft = deleted)
        deck.add(0, photo)
    }

    fun restore(photo: Photo) {
        trashIds.remove(photo.id)
        trash.removeAll { it.id == photo.id }
        store.write(IdStore.TRASH, trashIds)
        history.removeAll { it.first.id == photo.id }
        undoCount = history.size
        if (deck.none { it.id == photo.id }) deck.add(0, photo)
    }

    fun restoreAll() {
        val items = trash.toList()
        items.asReversed().forEach { restore(it) }
    }

    fun resetKept() {
        keptIds.clear()
        store.write(IdStore.KEPT, keptIds)
        history.removeAll { !it.second }
        undoCount = history.size
        rebuild()
    }

    fun onPermanentlyDeleted(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val set = ids.toHashSet()
        trashIds.removeAll(set)
        store.write(IdStore.TRASH, trashIds)
        trash.removeAll { it.id in set }
        history.removeAll { it.first.id in set }
        undoCount = history.size
        allPhotos = allPhotos.filter { it.id !in set }
        totalCount = allPhotos.size
    }

    /**
     * Xóa trực tiếp cho Android 10 trở xuống.
     * Trả về IntentSender nếu hệ thống cần người dùng cho phép (Android 10).
     */
    suspend fun deleteLegacy(photos: List<Photo>): IntentSender? {
        val resolver = getApplication<Application>().contentResolver
        val done = ArrayList<Long>()
        var sender: IntentSender? = null
        withContext(Dispatchers.IO) {
            for (p in photos) {
                try {
                    resolver.delete(p.uri, null, null)
                    done.add(p.id)
                } catch (e: SecurityException) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                        sender = e.userAction.actionIntent.intentSender
                        break
                    }
                }
            }
        }
        onPermanentlyDeleted(done)
        return sender
    }
}
