package com.luotanh.gallery.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luotanh.gallery.GalleryViewModel
import com.luotanh.gallery.data.Photo
import kotlinx.coroutines.launch

private fun canManageMedia(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && MediaStore.canManageMedia(context)

@Composable
fun TrashScreen(
    vm: GalleryViewModel,
    onBack: () -> Unit,
    onOpenPhoto: (Photo) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var manage by remember { mutableStateOf(canManageMedia(context)) }
    var pending by remember { mutableStateOf<List<Photo>>(emptyList()) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { manage = canManageMedia(context) }

    lateinit var runDelete: (List<Photo>) -> Unit

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                vm.onPermanentlyDeleted(pending.map { it.id })
                pending = emptyList()
                vm.load()
            } else {
                // Android 10: đã được cấp quyền cho ảnh này -> xóa tiếp phần còn lại
                runDelete(pending)
            }
        }
    }

    runDelete = { photos ->
        if (photos.isNotEmpty()) {
            pending = photos
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, photos.map { it.uri })
                launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            } else {
                scope.launch {
                    val sender = vm.deleteLegacy(photos)
                    if (sender != null) {
                        pending = vm.trash.filter { t -> photos.any { it.id == t.id } }
                        launcher.launch(IntentSenderRequest.Builder(sender).build())
                    } else {
                        pending = emptyList()
                        vm.load()
                    }
                }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(BgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text("Thùng rác", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("${vm.trash.size} ảnh · chạm để xem, nút ↻ để khôi phục", color = TextDim, fontSize = 12.sp)
            }
        }

        if (!manage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && vm.trash.isNotEmpty()) {
            Row(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface2)
                    .clickable {
                        val intent = Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA)
                            .setData(Uri.parse("package:" + context.packageName))
                        runCatching { context.startActivity(intent) }
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Mẹo: bật quyền \"Quản lý phương tiện\" để xóa vĩnh viễn mà hệ thống không hỏi lại. Chạm để bật.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
            }
        }

        Box(Modifier.weight(1f)) {
            if (vm.trash.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = TextDim,
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Thùng rác trống", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Ảnh bạn lướt sang trái sẽ nằm ở đây và có thể khôi phục.",
                        color = TextDim,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(vm.trash, key = { it.id }) { photo ->
                        Box(
                            Modifier
                                .animateItem()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Surface1)
                                .clickable { onOpenPhoto(photo) }
                        ) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(photo.uri)
                                    .size(360)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = photo.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                                    .clickable { vm.restore(photo) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Khôi phục",
                                    tint = KeepGreen,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (vm.trash.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.restoreAll() },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("Khôi phục tất cả", color = KeepGreen) }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = { confirm = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeleteRed)
                ) { Text("Xóa vĩnh viễn", color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Xóa vĩnh viễn ${vm.trash.size} ảnh?") },
            text = { Text("Ảnh sẽ bị xóa khỏi máy và không thể khôi phục trong ứng dụng này nữa.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    runDelete(vm.trash.toList())
                }) { Text("Xóa", color = DeleteRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("Hủy") }
            },
            containerColor = Surface1
        )
    }
}
