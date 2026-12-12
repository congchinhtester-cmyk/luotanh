package com.luotanh.gallery.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.luotanh.gallery.GalleryViewModel
import com.luotanh.gallery.UndoEnter
import com.luotanh.gallery.data.Photo
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SwipeScreen(
    vm: GalleryViewModel,
    partialAccess: Boolean,
    onRequestMore: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenPhoto: (Photo) -> Unit,
) {
    val progress = remember { mutableFloatStateOf(0f) }
    val deck = vm.deck

    Column(
        Modifier
            .fillMaxSize()
            .background(BgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ---------- Thanh trên ----------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 12.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Lướt Ảnh",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    "Còn ${deck.size} ảnh · Đã giữ ${vm.keptCount}",
                    fontSize = 13.sp,
                    color = TextDim
                )
            }
            IconButton(onClick = onOpenTrash, modifier = Modifier.size(52.dp)) {
                BadgedBox(badge = {
                    if (vm.trash.isNotEmpty()) {
                        Badge(containerColor = DeleteRed, contentColor = Color.White) {
                            Text(if (vm.trash.size > 999) "999+" else vm.trash.size.toString())
                        }
                    }
                }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Thùng rác", tint = Color.White)
                }
            }
        }

        val total = vm.totalCount
        val reviewed = (total - deck.size).coerceAtLeast(0)
        val animProgress by animateFloatAsState(
            if (total == 0) 0f else reviewed / total.toFloat(),
            label = "progress"
        )
        LinearProgressIndicator(
            progress = { animProgress },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 10.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(50)),
            color = Pink,
            trackColor = Surface2,
            drawStopIndicator = {},
        )

        if (partialAccess) {
            Text(
                "Bạn mới cho phép một số ảnh. Chạm để chọn thêm / cho phép tất cả",
                color = Orange,
                fontSize = 12.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRequestMore() }
                    .padding(horizontal = 22.dp, vertical = 2.dp)
            )
        }

        // ---------- Chồng thẻ ----------
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                vm.loading && deck.isEmpty() -> CircularProgressIndicator(color = Pink)
                deck.isEmpty() -> EmptyState(
                    hasKept = vm.keptCount > 0,
                    trashCount = vm.trash.size,
                    onReset = { vm.resetKept() },
                    onOpenTrash = onOpenTrash
                )
                else -> {
                    val visible = deck.take(3)
                    for (i in visible.indices.reversed()) {
                        val photo = visible[i]
                        key(photo.id) {
                            SwipeCard(
                                photo = photo,
                                index = i,
                                progress = progress,
                                pendingSwipe = if (i == 0) vm.pendingSwipe else null,
                                enter = vm.undoEnter?.takeIf { it.id == photo.id },
                                onEnterDone = { vm.undoEnter = null },
                                onSwiped = { dir ->
                                    progress.floatValue = 0f
                                    vm.swipe(photo, delete = dir < 0)
                                },
                                onClick = { onOpenPhoto(photo) },
                            )
                        }
                    }
                }
            }
        }

        // ---------- Nút hành động ----------
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val enabled = deck.isNotEmpty() && vm.pendingSwipe == null
            RoundAction(
                icon = Icons.Rounded.Close,
                tint = DeleteRed,
                size = 68.dp,
                enabled = enabled,
                glow = 0f,
                description = "Xóa",
                onClick = { vm.requestSwipe(-1) }
            )
            Spacer(Modifier.width(26.dp))
            RoundAction(
                icon = Icons.Rounded.Refresh,
                tint = Orange,
                size = 50.dp,
                enabled = vm.undoCount > 0 && vm.pendingSwipe == null,
                glow = 0f,
                description = "Hoàn tác",
                onClick = { vm.undo() }
            )
            Spacer(Modifier.width(26.dp))
            RoundAction(
                icon = Icons.Rounded.Favorite,
                tint = KeepGreen,
                size = 68.dp,
                enabled = enabled,
                glow = 0f,
                description = "Giữ",
                onClick = { vm.requestSwipe(1) }
            )
        }
    }
}

@Composable
private fun SwipeCard(
    photo: Photo,
    index: Int,
    progress: MutableFloatState,
    pendingSwipe: Int?,
    enter: UndoEnter?,
    onEnterDone: () -> Unit,
    onSwiped: (Int) -> Unit,
    onClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val isTop = index == 0
    val shape = RoundedCornerShape(30.dp)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val threshold = widthPx * 0.27f

        val offset = remember {
            Animatable(
                if (enter != null) Offset(if (enter.fromLeft) -widthPx * 1.5f else widthPx * 1.5f, -60f)
                else Offset.Zero,
                Offset.VectorConverter
            )
        }
        var flying by remember { mutableStateOf(false) }
        var crossed by remember { mutableStateOf(false) }

        fun flyOut(dir: Int) {
            if (flying) return
            flying = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                val y = offset.value.y
                offset.animateTo(
                    Offset(dir * widthPx * 1.6f, y + if (y == 0f) 80f else y * 0.6f),
                    tween(300, easing = FastOutLinearInEasing)
                )
                onSwiped(dir)
            }
        }

        // Hoạt ảnh quay lại khi hoàn tác
        LaunchedEffect(Unit) {
            if (enter != null) {
                offset.animateTo(Offset.Zero, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
                onEnterDone()
            }
        }
        LaunchedEffect(pendingSwipe) {
            if (pendingSwipe != null) flyOut(pendingSwipe)
        }
        if (isTop) {
            LaunchedEffect(Unit) {
                snapshotFlow { offset.value.x }.collect {
                    progress.floatValue = (abs(it) / threshold).coerceIn(0f, 1f)
                }
            }
        }

        val p = if (isTop) 0f else progress.floatValue
        val scale by animateFloatAsState(
            when (index) {
                0 -> 1f
                1 -> 0.93f + 0.07f * p
                else -> 0.86f + 0.07f * p
            },
            spring(stiffness = Spring.StiffnessMediumLow),
            label = "scale"
        )
        val lift: Dp by animateDpAsState(
            when (index) {
                0 -> 0.dp
                1 -> 16.dp * (1f - p)
                else -> 32.dp - 16.dp * p
            },
            spring(stiffness = Spring.StiffnessMediumLow),
            label = "lift"
        )
        val dim by animateFloatAsState(
            when (index) {
                0 -> 0f
                1 -> 0.25f * (1f - p)
                else -> 0.5f - 0.25f * p
            },
            label = "dim"
        )

        val dragMod = if (isTop) {
            Modifier
                .pointerInput(photo.id) {
                    detectDragGestures(
                        onDragStart = { crossed = false },
                        onDragEnd = {
                            val x = offset.value.x
                            if (abs(x) > threshold) {
                                flyOut(if (x > 0) 1 else -1)
                            } else {
                                scope.launch {
                                    offset.animateTo(
                                        Offset.Zero,
                                        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { offset.animateTo(Offset.Zero, spring(dampingRatio = 0.55f)) }
                        },
                        onDrag = { change, drag ->
                            if (!flying) {
                                change.consume()
                                val next = offset.value + drag
                                scope.launch { offset.snapTo(next) }
                                val over = abs(next.x) > threshold
                                if (over != crossed) {
                                    crossed = over
                                    if (over) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    )
                }
                .pointerInput(photo.id) {
                    detectTapGestures(onTap = { if (!flying) onClick() })
                }
        } else Modifier

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val o = offset.value
                    translationX = o.x
                    translationY = o.y + lift.toPx()
                    rotationZ = (o.x / widthPx) * 16f
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0.85f)
                }
                .shadow(if (isTop) 22.dp else 8.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .background(Surface1)
                .then(dragMod)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .size(1200)
                    .crossfade(250)
                    .build(),
                contentDescription = photo.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Lớp mờ cho thẻ phía sau
            if (dim > 0.01f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dim))
                )
            }

            // Dải chuyển màu + thông tin
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                        )
                    )
            )
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
            ) {
                Text(
                    photo.name,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOf(formatDate(photo.dateMillis), formatSize(photo.size))
                    .filter { it.isNotEmpty() }
                    .joinToString("  ·  ")
                if (meta.isNotEmpty()) {
                    Text(meta, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                }
                Text("Chạm để phóng to", color = Color.White.copy(alpha = 0.5f), fontSize = 11.sp)
            }

            if (isTop) {
                val ratio = offset.value.x / threshold
                val keepA = ratio.coerceIn(0f, 1f)
                val delA = (-ratio).coerceIn(0f, 1f)
                if (keepA > 0f || delA > 0f) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                if (keepA > 0f) KeepGreen.copy(alpha = 0.22f * keepA)
                                else DeleteRed.copy(alpha = 0.22f * delA)
                            )
                    )
                }
                Stamp(
                    text = "GIỮ",
                    color = KeepGreen,
                    alpha = keepA,
                    angle = -16f,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(26.dp)
                )
                Stamp(
                    text = "XÓA",
                    color = DeleteRed,
                    alpha = delA,
                    angle = 16f,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(26.dp)
                )
            }
        }
    }
}

@Composable
private fun Stamp(text: String, color: Color, alpha: Float, angle: Float, modifier: Modifier) {
    if (alpha <= 0f) return
    Box(
        modifier
            .scale(0.8f + 0.2f * alpha)
            .rotate(angle)
            .alpha(alpha)
            .border(4.dp, color, RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Text(text, color = color, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
    }
}

@Composable
private fun RoundAction(
    icon: ImageVector,
    tint: Color,
    size: Dp,
    enabled: Boolean,
    glow: Float,
    description: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) 0.86f else 1f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    Box(
        Modifier
            .size(size)
            .scale(s)
            .shadow(14.dp, CircleShape, ambientColor = tint, spotColor = tint)
            .clip(CircleShape)
            .background(Surface1)
            .border(2.dp, tint.copy(alpha = if (enabled) 0.55f + 0.45f * glow else 0.15f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

@Composable
private fun EmptyState(hasKept: Boolean, trashCount: Int, onReset: () -> Unit, onOpenTrash: () -> Unit) {
    Column(
        Modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🎉", fontSize = 64.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Đã lướt hết ảnh!",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (trashCount > 0) "Có $trashCount ảnh trong thùng rác. Bạn có thể khôi phục hoặc xóa vĩnh viễn."
            else "Thư viện của bạn đã gọn gàng.",
            color = TextDim,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        if (trashCount > 0) {
            Button(
                onClick = onOpenTrash,
                colors = ButtonDefaults.buttonColors(containerColor = Pink)
            ) { Text("Mở thùng rác") }
            Spacer(Modifier.height(8.dp))
        }
        if (hasKept) {
            Button(
                onClick = onReset,
                colors = ButtonDefaults.buttonColors(containerColor = Surface2)
            ) { Text("Lướt lại các ảnh đã giữ", color = Color.White) }
        }
    }
}
