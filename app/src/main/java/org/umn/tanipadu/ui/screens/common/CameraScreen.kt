package org.umn.tanipadu.ui.screens.common

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import java.io.File
import org.umn.tanipadu.ui.components.EmptyState
import org.umn.tanipadu.ui.components.PrimaryButton
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SecondaryButton

@Composable
fun CameraScreen(
    onClose: () -> Unit,
    onUse: (String) -> Unit,
    title: String = "Foto Panen",
    hint: String = "Pastikan panen terlihat jelas dan terang",
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var permitted by remember { mutableStateOf(hasPermission()) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { permitted = hasPermission() }
    LaunchedEffect(Unit) {
        if (!permitted && !requested) {
            requested = true
            permission.launch(Manifest.permission.CAMERA)
        }
    }

    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var front by rememberSaveable { mutableStateOf(false) }
    var flash by rememberSaveable { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var taking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasFlash by remember { mutableStateOf(false) }
    var canSwitch by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(true) }
    DisposableEffect(Unit) { onDispose { active = false } }
    fun discard() {
        photo?.let { File(it).delete() }
        photo = null
    }
    fun close() {
        if (!active) return
        active = false
        discard()
        onClose()
    }
    BackHandler(onBack = ::close)

    if (!permitted && photo == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader(title, onBack = ::close)
            EmptyState(
                "Izin kamera diperlukan",
                "Izinkan kamera dulu. Kalau sudah ditolak, buka Pengaturan.",
                Icons.Outlined.PhotoCamera,
                "Izinkan Kamera",
                { permission.launch(Manifest.permission.CAMERA) },
            )
            Box(Modifier.padding(horizontal = 24.dp)) {
                SecondaryButton("Buka Pengaturan", {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                })
            }
        }
        return
    }

    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.inverseSurface)) {
        if (photo == null && permitted) {
            val view = remember(context) {
                PreviewView(context).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
            DisposableEffect(owner, view, front) {
                var attached = true
                val future = ProcessCameraProvider.getInstance(context)
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
                    .build()
                future.addListener({
                    if (attached) {
                        try {
                            val provider = future.get()
                            val back = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                            val selfie = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                            canSwitch = back && selfie
                            val selector = if (selfie && (front || !back)) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            val camera = provider.bindToLifecycle(owner, selector, preview, capture)
                            hasFlash = camera.cameraInfo.hasFlashUnit()
                            capture.flashMode = if (flash && hasFlash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                            imageCapture = capture
                            error = null
                        } catch (_: Exception) {
                            error = "Kamera tidak bisa dibuka di perangkat ini."
                        }
                    }
                }, executor)
                onDispose {
                    attached = false
                    imageCapture = null
                    if (future.isDone) runCatching { future.get().unbind(preview, capture) }
                }
            }
        } else {
            AsyncImage(
                model = photo?.let(::File),
                contentDescription = "Pratinjau foto",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        if (photo == null && imageCapture != null) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.48f).align(Alignment.Center).padding(horizontal = 40.dp)) {
                val corners = listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd)
                corners.forEach { corner ->
                    Box(Modifier.align(corner).size(32.dp)) {
                        val top = corner == Alignment.TopStart || corner == Alignment.TopEnd
                        val start = corner == Alignment.TopStart || corner == Alignment.BottomStart
                        Box(Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
                            .fillMaxWidth().height(3.dp).background(colors.inverseOnSurface))
                        Box(Modifier.align(if (start) Alignment.CenterStart else Alignment.CenterEnd)
                            .fillMaxHeight().width(3.dp).background(colors.inverseOnSurface))
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(colors.surface.copy(alpha = 0.9f)).statusBarsPadding().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::close) { Icon(Icons.Outlined.Close, "Tutup kamera") }
            Text(
                if (photo == null) title else "Pratinjau Foto",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(
                enabled = hasFlash && !taking && photo == null,
                onClick = {
                    flash = !flash
                    imageCapture?.flashMode = if (flash) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
                },
            ) {
                Icon(if (flash) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff, "Lampu kilat")
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(colors.surface.copy(alpha = 0.92f))
                .navigationBarsPadding().padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val captured = photo
            if (captured != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton("Ulangi", ::discard, Modifier.weight(1f))
                    PrimaryButton("Pakai Foto", {
                        if (active) {
                            active = false
                            onUse(captured)
                        }
                    }, Modifier.weight(1f), icon = Icons.Filled.Check)
                }
            } else {
                Text(error ?: hint, style = MaterialTheme.typography.bodySmall, color = if (error == null) colors.onSurface else colors.error)
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(48.dp))
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(76.dp).border(3.dp, colors.primary, CircleShape).padding(6.dp)
                            .clip(CircleShape).background(colors.primaryContainer)
                            .clickable(enabled = imageCapture != null && !taking, onClickLabel = "Jepret foto", role = Role.Button) {
                                val capture = imageCapture ?: return@clickable
                                val file = runCatching {
                                    val directory = File(context.filesDir, "foto").apply { mkdirs() }
                                    File.createTempFile("tani-", ".jpg", directory)
                                }.getOrElse {
                                    error = "Foto tidak bisa disimpan. Periksa ruang penyimpanan."
                                    return@clickable
                                }
                                taking = true
                                error = null
                                try {
                                    capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), executor,
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                                if (active) {
                                                    taking = false
                                                    photo = file.absolutePath
                                                } else {
                                                    file.delete()
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                file.delete()
                                                if (active) {
                                                    taking = false
                                                    error = "Foto gagal diambil. Coba lagi."
                                                }
                                            }
                                        },
                                    )
                                } catch (_: Exception) {
                                    file.delete()
                                    taking = false
                                    error = "Foto gagal diambil. Coba lagi."
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (taking) CircularProgressIndicator(Modifier.size(24.dp))
                        else Icon(Icons.Outlined.PhotoCamera, "Ambil foto", tint = colors.onPrimaryContainer)
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { front = !front }, enabled = canSwitch && !taking) {
                        Icon(Icons.Outlined.Cameraswitch, "Ganti kamera")
                    }
                }
            }
        }
    }
}
