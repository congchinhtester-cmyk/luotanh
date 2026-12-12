package com.luotanh.gallery

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luotanh.gallery.data.Photo
import com.luotanh.gallery.ui.BgBrush
import com.luotanh.gallery.ui.DeleteRed
import com.luotanh.gallery.ui.KeepGreen
import com.luotanh.gallery.ui.LuotAnhTheme
import com.luotanh.gallery.ui.Pink
import com.luotanh.gallery.ui.PhotoViewer
import com.luotanh.gallery.ui.SwipeScreen
import com.luotanh.gallery.ui.TextDim
import com.luotanh.gallery.ui.TrashScreen
import com.luotanh.gallery.ui.ViewerAction

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LuotAnhTheme {
                val vm: GalleryViewModel = viewModel()
                AppRoot(vm)
            }
        }
    }
}

private fun requiredPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    Build.VERSION.SDK_INT >= 29 -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    else -> arrayOf(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    )
}

private fun granted(ctx: Context, p: String) =
    ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

/** 0 = không có quyền, 1 = một phần ảnh (Android 14+), 2 = toàn bộ */
private fun accessLevel(ctx: Context): Int = when {
    Build.VERSION.SDK_INT >= 33 && granted(ctx, Manifest.permission.READ_MEDIA_IMAGES) -> 2
    Build.VERSION.SDK_INT >= 34 && granted(ctx, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) -> 1
    Build.VERSION.SDK_INT < 33 && granted(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) -> 2
    else -> 0
}

private enum class Screen { Swipe, Trash }

@Composable
fun AppRoot(vm: GalleryViewModel) {
    val ctx = LocalContext.current
    var access by remember { mutableStateOf(accessLevel(ctx)) }
    var asked by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        asked = true
        access = accessLevel(ctx)
        if (access > 0) vm.load()
    }

    // Lần đầu mở app: tự động xin quyền
    LaunchedEffect(Unit) {
        if (access == 0) permLauncher.launch(requiredPermissions())
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = accessLevel(ctx)
        if (access > 0) vm.load()
    }

    if (access == 0) {
        PermissionScreen(
            asked = asked,
            onGrant = { permLauncher.launch(requiredPermissions()) },
            onSettings = {
                val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:" + ctx.packageName))
                runCatching { ctx.startActivity(i) }
            }
        )
        return
    }

    var screen by remember { mutableStateOf(Screen.Swipe) }
    var viewer by remember { mutableStateOf<Photo?>(null) }
    var viewerFromTrash by remember { mutableStateOf(false) }
    var lastViewer by remember { mutableStateOf<Photo?>(null) }

    BackHandler(enabled = viewer != null) { viewer = null }
    BackHandler(enabled = viewer == null && screen == Screen.Trash) { screen = Screen.Swipe }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                if (targetState == Screen.Trash) {
                    (slideInHorizontally(tween(350)) { it } + fadeIn(tween(350))) togetherWith
                        (slideOutHorizontally(tween(350)) { -it / 3 } + fadeOut(tween(250)))
                } else {
                    (slideInHorizontally(tween(350)) { -it / 3 } + fadeIn(tween(350))) togetherWith
                        (slideOutHorizontally(tween(350)) { it } + fadeOut(tween(250)))
                }
            },
            label = "screen"
        ) { s ->
            when (s) {
                Screen.Swipe -> SwipeScreen(
                    vm = vm,
                    partialAccess = access == 1,
                    onRequestMore = { permLauncher.launch(requiredPermissions()) },
                    onOpenTrash = { screen = Screen.Trash },
                    onOpenPhoto = { viewerFromTrash = false; lastViewer = it; viewer = it }
                )
                Screen.Trash -> TrashScreen(
                    vm = vm,
                    onBack = { screen = Screen.Swipe },
                    onOpenPhoto = { viewerFromTrash = true; lastViewer = it; viewer = it }
                )
            }
        }

        AnimatedVisibility(
            visible = viewer != null,
            enter = fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.85f),
            exit = fadeOut(tween(200)) + scaleOut(tween(220), targetScale = 0.9f)
        ) {
            val p = lastViewer
            if (p != null) {
                PhotoViewer(
                    photo = p,
                    onClose = { viewer = null },
                    actions = {
                        if (viewerFromTrash) {
                            ViewerAction("↻  Khôi phục", KeepGreen) {
                                vm.restore(p); viewer = null
                            }
                        } else {
                            ViewerAction("✕  Xóa", DeleteRed) {
                                viewer = null; vm.requestSwipe(-1)
                            }
                            ViewerAction("♥  Giữ", KeepGreen) {
                                viewer = null; vm.requestSwipe(1)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionScreen(asked: Boolean, onGrant: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(BgBrush)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("🖼️", fontSize = 72.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "Cho phép truy cập ảnh",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Lướt Ảnh cần quyền đọc thư viện ảnh để hiển thị và giúp bạn dọn dẹp. " +
                "Ảnh chỉ được xử lý trên máy, không gửi đi đâu cả.",
            color = TextDim,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onGrant,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pink),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) { Text("Cấp quyền", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        if (asked) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onSettings) {
                Text("Mở Cài đặt ứng dụng", color = Color.White.copy(alpha = 0.8f))
            }
        }
        Spacer(Modifier.size(1.dp))
    }
}
