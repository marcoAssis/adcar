package br.app.king.plateoff.feature.editor

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.core.detection.PhotoCheck
import br.app.king.plateoff.R
import br.app.king.plateoff.ui.theme.adCarChipColors
import br.app.king.plateoff.core.geometry.MaskGeometry
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.storage.Exporter
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DragMode { NONE, MOVE, RESIZE, PAN, TRANSFORM }

@Composable
fun EditorScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val vm: EditorViewModel = viewModel {
        EditorViewModel(context.applicationContext as Application, createSavedStateHandle())
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmNoMasks by remember { mutableStateOf<ExportAction?>(null) }
    var showOriginal by remember { mutableStateOf(false) }

    val savedMsg = stringResource(R.string.saved)
    val failedMsg = stringResource(R.string.export_failed)
    val reducedFmt = stringResource(R.string.resolution_reduced)
    val permissionMsg = stringResource(R.string.storage_permission_needed)

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is EditorEvent.Saved -> snackbar.showSnackbar(
                    listOfNotNull(savedMsg, e.reducedToPx?.let { String.format(reducedFmt, it) }).joinToString(" "),
                )
                is EditorEvent.Share -> {
                    context.startActivity(e.intent)
                    e.reducedToPx?.let { snackbar.showSnackbar(String.format(reducedFmt, it)) }
                }
                EditorEvent.ExportFailed -> snackbar.showSnackbar(failedMsg)
            }
        }
    }

    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.export(ExportAction.SAVE)
    }
    var pendingPermissionMsg by remember { mutableStateOf(false) }
    LaunchedEffect(pendingPermissionMsg) {
        if (pendingPermissionMsg) {
            snackbar.showSnackbar(permissionMsg)
            pendingPermissionMsg = false
        }
    }

    fun runExport(action: ExportAction) {
        if (action == ExportAction.SAVE && Exporter.needsLegacyPermission() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingPermissionMsg = true
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            vm.export(action)
        }
    }

    fun requestExport(action: ExportAction) {
        if (state.masks.isEmpty()) confirmNoMasks = action else runExport(action)
    }

    // Voltar (botão, gesto do sistema ou "Nova foto") descarta a captura temporária: confirma se há trabalho não salvo.
    var confirmDiscard by remember { mutableStateOf(false) }
    val requestClose = { if (state.hasUnexportedWork && !state.loadFailed) confirmDiscard = true else onClose() }
    BackHandler(onBack = requestClose)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Layout para 320 dp e fonte 200% (plano 1.2, seção 11): a foto sempre mantém espaço; ferramentas rolam numa
        // área limitada e as ações de exportar ficam fixas embaixo, quebrando linha se precisar.
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val toolsMaxHeight = maxHeight * 0.25f
            Column(Modifier.fillMaxSize()) {
                TopBar(state, requestClose, vm::undo, vm::redo, onCompare = { showOriginal = it }, onNewPhoto = requestClose.takeUnless { state.listingMode })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    ImageArea(state, showOriginal, vm, Modifier.fillMaxSize())
                    StatusBanner(state, vm::hideSuspects, Modifier.align(Alignment.TopCenter))
                }
                Column(Modifier.fillMaxWidth().heightIn(max = toolsMaxHeight).verticalScroll(rememberScrollState())) {
                    ToolBar(state, vm)
                }
                if (state.listingMode) {
                    DoneBar(onDone = onClose)
                } else {
                    ActionBar(
                        enabled = state.original != null && !state.exporting,
                        onSave = { requestExport(ExportAction.SAVE) },
                        onShare = { requestExport(ExportAction.SHARE) },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
        if (state.exporting) {
            Box(Modifier.fillMaxSize().background(Color(0x88000000)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.exporting), color = Color.White, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) { Text(stringResource(R.string.discard_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.keep_editing)) } },
        )
    }

    confirmNoMasks?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmNoMasks = null },
            title = { Text(stringResource(R.string.no_masks_title)) },
            text = { Text(stringResource(R.string.no_masks_body)) },
            confirmButton = {
                TextButton(onClick = { confirmNoMasks = null; runExport(action) }) { Text(stringResource(R.string.export_anyway)) }
            },
            dismissButton = { TextButton(onClick = { confirmNoMasks = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun TopBar(
    state: EditorUiState,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCompare: (Boolean) -> Unit,
    onNewPhoto: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
        onNewPhoto?.let { IconButton(onClick = it) { Icon(Icons.Outlined.AddAPhoto, stringResource(R.string.new_photo)) } }
        Box(Modifier.weight(1f))
        IconButton(onClick = onUndo, enabled = state.canUndo) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo)) }
        IconButton(onClick = onRedo, enabled = state.canRedo) { Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo)) }
        // Original só enquanto o botão estiver pressionado (plano: nunca visível por padrão).
        Box(
            Modifier.padding(8.dp).pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    onCompare(true)
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    onCompare(false)
                }
            },
        ) {
            Icon(Icons.Outlined.CompareArrows, stringResource(R.string.compare_original), tint = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun StatusBanner(state: EditorUiState, onHideSuspects: () -> Unit, modifier: Modifier) {
    val text = when {
        state.loadFailed -> stringResource(R.string.image_load_failed)
        state.check == PhotoCheck.POSSIBLE_PLATE && state.suspects.isNotEmpty() ->
            pluralStringResource(R.plurals.detection_check_possible, state.suspects.size, state.suspects.size)
        state.check == PhotoCheck.NO_PLATE_EXTERIOR -> stringResource(R.string.detection_check_none)
        state.check == PhotoCheck.LOW_CONFIDENCE -> stringResource(R.string.detection_check_low)
        else -> when (val d = state.detection) {
            DetectionStatus.Running -> stringResource(R.string.detecting)
            DetectionStatus.Unavailable -> stringResource(R.string.detection_unavailable)
            DetectionStatus.Failed -> stringResource(R.string.detection_failed)
            is DetectionStatus.Found ->
                if (d.count == 0) stringResource(R.string.detection_none)
                else pluralStringResource(R.plurals.detection_found, d.count, d.count)
            DetectionStatus.Restored -> null
        }
    } ?: return
    // Faixa sobre a foto: 2 linhas, toque expande; pode ser fechada (volta se o status mudar).
    var dismissedText by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    if (dismissedText == text) return
    Row(
        modifier.fillMaxWidth().padding(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f), MaterialTheme.shapes.medium)
            .clickable { expanded = !expanded }
            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        )
        if (state.suspects.isNotEmpty()) {
            TextButton(onClick = onHideSuspects) { Text(stringResource(R.string.hide_suspects)) }
        }
        IconButton(onClick = { dismissedText = text }) {
            Icon(Icons.Outlined.Close, stringResource(R.string.dismiss), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Modo anúncio: as máscaras já estão salvas no rascunho; só confirmar e voltar à revisão. */
@Composable
private fun DoneBar(onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(
            stringResource(R.string.review_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(stringResource(R.string.done), maxLines = 1, softWrap = false)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionBar(enabled: Boolean, onSave: () -> Unit, onShare: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text(
            stringResource(R.string.review_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        // Lado a lado quando cabem; senão cada um vai para sua linha, ocupando a largura — nunca trunca o rótulo.
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            Button(onClick = onSave, enabled = enabled, contentPadding = padding, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.save), maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
            }
            // Ação secundária em contorno (menta do Brand Kit é só para destaque pontual).
            OutlinedButton(onClick = onShare, enabled = enabled, contentPadding = padding, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.share), maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

@Composable
private fun ImageArea(state: EditorUiState, showOriginal: Boolean, vm: EditorViewModel, modifier: Modifier) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val original = state.original
    val currentState by rememberUpdatedState(state)
    val density = LocalDensity.current
    val handleRadiusPx = with(density) { 28.dp.toPx() }
    val hitSlopPx = with(density) { 8.dp.toPx() }
    val accent = MaterialTheme.colorScheme.primary
    // Zoom/pan sobrevivem à rotação da tela; voltam ao encaixe quando a imagem muda.
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var tx by rememberSaveable { mutableFloatStateOf(0f) }
    var ty by rememberSaveable { mutableFloatStateOf(0f) }

    Box(modifier.background(Color.Black).clipToBounds().onSizeChanged { box = it }) {
        if (original == null || box == IntSize.Zero) {
            if (!state.loadFailed) CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }
        val iw = original.width
        val ih = original.height
        val viewport = Viewport(zoom, tx, ty).clamped(box.width, box.height, iw, ih)
        val fit = viewport.fit(box.width, box.height, iw, ih)
        val currentViewport by rememberUpdatedState(viewport)
        val shown = if (showOriginal) original else (state.rendered ?: original)
        val image = remember(shown) { shown.asImageBitmap() }

        fun apply(v: Viewport) {
            zoom = v.zoom; tx = v.tx; ty = v.ty
        }

        // Arrastar máscara perto da borda não pode virar o gesto "voltar" do sistema. O Android só respeita 200 dp de
        // exclusão por borda (os de baixo, se pedir mais), então a faixa acompanha a máscara selecionada ou a última.
        val focusMask = state.selected ?: state.masks.lastOrNull()
        val bandHalf = with(density) { 100.dp.toPx() }
        val focusY = focusMask?.let { fit.toScreen(MaskGeometry.center(it, iw, ih)).y }
        Canvas(
            Modifier.fillMaxSize().systemGestureExclusion { coords ->
                val h = coords.size.height.toFloat()
                val w = coords.size.width.toFloat()
                if (focusY == null) Rect(0f, 0f, 0f, 0f)
                else Rect(0f, (focusY - bandHalf).coerceIn(0f, h), w, (focusY + bandHalf).coerceIn(0f, h))
            }.pointerInput(iw, ih) {
                val slop = viewConfiguration.touchSlop
                var lastTapTime = 0L
                var lastTapPos = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val f0 = currentViewport.fit(size.width, size.height, iw, ih)
                    val s0 = currentState
                    val selected = s0.selected
                    val handle = selected?.let { f0.toScreen(MaskGeometry.corners(it, iw, ih)[2]) }
                    val p0 = f0.toImage(down.position.x, down.position.y)
                    val hit = s0.masks.lastOrNull { MaskGeometry.contains(it, iw, ih, p0, slopPx = hitSlopPx / f0.scale) }
                    var mode = when {
                        selected != null && handle != null &&
                            hypot(down.position.x - handle.x, down.position.y - handle.y) <= handleRadiusPx -> DragMode.RESIZE
                        hit != null -> DragMode.MOVE
                        else -> DragMode.PAN
                    }
                    val targetId = if (mode == DragMode.RESIZE) selected?.id else hit?.id
                    var dragged = false
                    var maskGestureOpen = false
                    var travel = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed == 0) break
                        if (pressed >= 2) {
                            if (maskGestureOpen) { vm.endGesture(); maskGestureOpen = false }
                            mode = DragMode.TRANSFORM
                            dragged = true
                            val c = event.calculateCentroid(useCurrent = true)
                            val pan = event.calculatePan()
                            apply(
                                currentViewport.transformed(
                                    event.calculateZoom(), c.x, c.y, pan.x, pan.y, size.width, size.height, iw, ih,
                                ),
                            )
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.pressed } ?: break
                        val delta = change.positionChange()
                        travel += delta.getDistance()
                        if (!dragged && travel < slop) continue
                        if (!dragged) {
                            dragged = true
                            if (mode == DragMode.MOVE || mode == DragMode.RESIZE) {
                                targetId?.let(vm::select)
                                vm.beginGesture()
                                maskGestureOpen = true
                            }
                        }
                        val f = currentViewport.fit(size.width, size.height, iw, ih)
                        val mask = currentState.masks.firstOrNull { it.id == targetId }
                        when (mode) {
                            DragMode.MOVE -> mask?.let {
                                vm.updateLive(MaskGeometry.moveBy(it, iw, ih, delta.x / f.scale, delta.y / f.scale))
                            }
                            DragMode.RESIZE -> mask?.let {
                                vm.updateLive(MaskGeometry.resizeToHandle(it, iw, ih, f.toImage(change.position.x, change.position.y)))
                            }
                            DragMode.PAN -> if (currentViewport.zoom > 1f) {
                                apply(currentViewport.transformed(1f, 0f, 0f, delta.x, delta.y, size.width, size.height, iw, ih))
                            }
                            else -> Unit
                        }
                        change.consume()
                    }
                    if (maskGestureOpen) vm.endGesture()

                    if (!dragged) {
                        // Toque: seleciona. Duplo toque fora de máscara: alterna encaixe ↔ zoom no ponto.
                        val now = down.uptimeMillis
                        val isDouble = now - lastTapTime < viewConfiguration.doubleTapTimeoutMillis &&
                            (down.position - lastTapPos).getDistance() < slop * 3
                        if (isDouble && hit == null) {
                            val v = currentViewport
                            val factor = if (v.zoom > 1.05f) Viewport.MIN_ZOOM / v.zoom else Viewport.DOUBLE_TAP_ZOOM / v.zoom
                            apply(v.transformed(factor, down.position.x, down.position.y, 0f, 0f, size.width, size.height, iw, ih))
                            lastTapTime = 0L
                        } else {
                            vm.select(hit?.id)
                            lastTapTime = now
                            lastTapPos = down.position
                        }
                    }
                }
            },
        ) {
            drawImage(
                image,
                dstOffset = IntOffset(fit.offsetX.roundToInt(), fit.offsetY.roundToInt()),
                dstSize = IntSize((iw * fit.scale).roundToInt(), (ih * fit.scale).roundToInt()),
            )
            if (showOriginal) return@Canvas
            // Possíveis placas: contorno tracejado âmbar sobre traço escuro (visível em fundo claro e escuro).
            for (s in state.suspects) {
                val pts = MaskGeometry.corners(s, iw, ih).map(fit::toScreen)
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                }
                drawPath(path, color = Color(0xCC141B26), style = Stroke(width = 4.dp.toPx()))
                drawPath(path, color = Color(0xFFFFB020), style = Stroke(width = 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
            }
            for (mask in state.masks) {
                val pts = MaskGeometry.corners(mask, iw, ih).map(fit::toScreen)
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                }
                val isSelected = mask.id == state.selectedId
                drawPath(
                    path,
                    color = if (isSelected) accent else Color.White.copy(alpha = 0.7f),
                    style = Stroke(
                        width = if (isSelected) 3.dp.toPx() else 1.5.dp.toPx(),
                        pathEffect = if (isSelected) null else PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    ),
                )
                if (isSelected) {
                    val h = Offset(pts[2].x, pts[2].y)
                    drawCircle(accent, radius = 10.dp.toPx(), center = h)
                    drawCircle(Color.White, radius = 4.dp.toPx(), center = h)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolBar(state: EditorUiState, vm: EditorViewModel) {
    val selected = state.selected
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        val current = selected?.style ?: state.defaultStyle
        val styles = listOf(
            MaskStyle.SOLID to R.string.style_solid,
            MaskStyle.PIXELATE to R.string.style_pixelate,
            MaskStyle.BLUR to R.string.style_blur,
        )
        // Chips quebram linha em telas estreitas / fonte grande, em vez de truncar o rótulo.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm::addMask, enabled = state.original != null) {
                Icon(Icons.Outlined.AddBox, stringResource(R.string.add_mask), tint = MaterialTheme.colorScheme.onBackground)
            }
            IconButton(onClick = vm::deleteSelected, enabled = selected != null) {
                Icon(Icons.Outlined.Delete, stringResource(R.string.delete_mask))
            }
            styles.forEach { (style, label) ->
                FilterChip(
                    colors = adCarChipColors(),
                    selected = current == style,
                    onClick = { vm.setStyle(style) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
        if (selected != null) {
            Text(
                stringResource(R.string.rotation),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
            Slider(
                value = selected.rotationDegrees,
                onValueChange = { value ->
                    vm.beginGestureOnce()
                    vm.updateLive(selected.copy(rotationDegrees = value))
                },
                onValueChangeFinished = vm::endGesture,
                valueRange = -90f..90f,
            )
        }
    }
}
