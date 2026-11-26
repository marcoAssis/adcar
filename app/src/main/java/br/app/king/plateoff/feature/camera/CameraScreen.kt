package br.app.king.plateoff.feature.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.app.king.plateoff.R
import br.app.king.plateoff.core.storage.TempStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.camera.core.FocusMeteringAction
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import java.util.concurrent.TimeUnit

/** Fundo dos ícones sobre a prévia: garante contraste com cenas claras. */
val ScrimColor = Color(0x66000000)

/**
 * Câmera reutilizável: prévia, foco por toque, zoom, flash e disparo. O destino da foto e a galeria ficam com quem
 * usa ([QuickCameraScreen] para uma foto avulsa; a câmera do anúncio para várias fotos).
 */
@Composable
fun CameraView(
    newCaptureFile: () -> File,
    onCaptured: (File) -> Unit,
    onGallery: () -> Unit,
    message: MutableState<Int?> = remember { mutableStateOf(null) },
    working: Boolean = false,
    topStart: @Composable () -> Unit = {},
    bottomEnd: @Composable () -> Unit = { Spacer(Modifier.size(56.dp)) },
    /** Dica no topo, entre os botões de fechar e flash (ex.: próximo ângulo sugerido). */
    topHint: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
        askedOnce = true
    }
    var capturing by remember { mutableStateOf(false) }
    val busy = capturing || working
    var message by message
    val openGallery = onGallery

    // Volta das configurações do Android com a permissão concedida.
    LifecycleResumeEffect(Unit) {
        hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission && !askedOnce) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (!hasPermission) {
            PermissionPanel(
                onGrant = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                },
                onGallery = openGallery,
            )
            return@Box
        }

        val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
        val imageCapture = remember {
            ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
        }
        var camera by remember { mutableStateOf<Camera?>(null) }
        var flashOn by rememberSaveable { mutableStateOf(false) }

        DisposableEffect(lifecycleOwner) {
            var provider: ProcessCameraProvider? = null
            val job = scope.launch {
                try {
                    val p = ProcessCameraProvider.awaitInstance(context)
                    provider = p
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    p.unbindAll()
                    camera = p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                } catch (_: Exception) {
                    message = R.string.camera_error
                }
            }
            onDispose {
                job.cancel()
                provider?.unbindAll()
            }
        }
        LaunchedEffect(flashOn) {
            imageCapture.flashMode = if (flashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        }

        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        // Toque para focar e pinça para zoom, sobre a prévia (mesmas coordenadas da PreviewView).
        var focusPoint by remember { mutableStateOf<Offset?>(null) }
        var focusTick by remember { mutableIntStateOf(0) }
        var zoomLabel by remember { mutableStateOf<Float?>(null) }
        var zoomTick by remember { mutableIntStateOf(0) }
        val currentCamera by rememberUpdatedState(camera)
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val cam = currentCamera ?: return@detectTapGestures
                        val point = previewView.meteringPointFactory.createPoint(pos.x, pos.y)
                        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                            .build()
                        runCatching { cam.cameraControl.startFocusAndMetering(action) }
                        focusPoint = pos
                        focusTick++
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        val cam = currentCamera ?: return@detectTransformGestures
                        val state = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                        val base = zoomLabel ?: state.zoomRatio
                        val ratio = (base * zoomChange).coerceIn(state.minZoomRatio, state.maxZoomRatio)
                        cam.cameraControl.setZoomRatio(ratio)
                        zoomLabel = ratio
                        zoomTick++
                    }
                },
        ) {
            focusPoint?.let { p ->
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Color.White, radius = 36.dp.toPx(), center = p, style = Stroke(width = 2.dp.toPx()))
                }
            }
            zoomLabel?.let { z ->
                Text(
                    "%.1f×".format(z),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Center)
                        .background(Color(0x99000000), MaterialTheme.shapes.small)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        LaunchedEffect(focusTick) {
            if (focusTick > 0) { kotlinx.coroutines.delay(1200); focusPoint = null }
        }
        LaunchedEffect(zoomTick) {
            if (zoomTick > 0) { kotlinx.coroutines.delay(1000); zoomLabel = null }
        }

        Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) { topStart() }
        Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp, start = 64.dp, end = 64.dp)) { topHint() }

        if (camera?.cameraInfo?.hasFlashUnit() == true) {
            IconButton(
                onClick = { flashOn = !flashOn },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp).background(ScrimColor, CircleShape),
            ) {
                Icon(
                    if (flashOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                    contentDescription = stringResource(if (flashOn) R.string.flash_on else R.string.flash_off),
                    tint = Color.White,
                )
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(vertical = 24.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Três colunas iguais: o disparo fica no centro qualquer que seja a largura dos lados.
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                IconButton(onClick = openGallery, modifier = Modifier.size(56.dp).background(ScrimColor, CircleShape)) {
                    Icon(Icons.Outlined.PhotoLibrary, stringResource(R.string.gallery), tint = Color.White)
                }
            }
            val captureLabel = stringResource(R.string.capture)
            Box(
                Modifier.size(76.dp).border(4.dp, Color.White, CircleShape).padding(8.dp)
                    .background(if (busy) Color.Gray else Color.White, CircleShape)
                    .semantics { contentDescription = captureLabel },
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    enabled = !busy,
                    modifier = Modifier.fillMaxSize(),
                    onClick = {
                        capturing = true
                        val file = newCaptureFile()
                        imageCapture.takePicture(
                            ImageCapture.OutputFileOptions.Builder(file).build(),
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                    capturing = false
                                    onCaptured(file)
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    capturing = false
                                    file.delete()
                                    message = R.string.capture_failed
                                }
                            },
                        )
                    },
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(28.dp), color = Color.Black)
                }
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { bottomEnd() }
        }
    }

    message?.let { res ->
        LaunchedEffect(res) {
            kotlinx.coroutines.delay(3000)
            message = null
        }
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp), contentAlignment = Alignment.TopCenter) {
            Text(
                stringResource(res),
                color = Color.White,
                modifier = Modifier.background(Color(0xCC000000), MaterialTheme.shapes.medium).padding(12.dp),
            )
        }
    }
}

@Composable
private fun PermissionPanel(onGrant: () -> Unit, onOpenSettings: () -> Unit, onGallery: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.camera_permission_body, stringResource(R.string.app_name)),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.camera_permission_grant)) }
        OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.open_settings)) }
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.open_gallery)) }
    }
}
