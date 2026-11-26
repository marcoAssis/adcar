package br.app.king.plateoff.feature.photos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.listing.VehicleType
import br.app.king.plateoff.core.listing.viewpoint
import br.app.king.plateoff.ui.theme.adCarChipColors
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

val PhotoAngle.labelRes get() = when (this) {
    PhotoAngle.FRONT_LEFT -> R.string.adcar_guide_front_left_title
    PhotoAngle.FRONT -> R.string.adcar_guide_front_title
    PhotoAngle.FRONT_RIGHT -> R.string.adcar_guide_front_right_title
    PhotoAngle.SIDE_RIGHT -> R.string.adcar_guide_side_right_title
    PhotoAngle.REAR_RIGHT -> R.string.adcar_guide_rear_right_title
    PhotoAngle.REAR -> R.string.adcar_guide_rear_title
    PhotoAngle.REAR_LEFT -> R.string.adcar_guide_rear_left_title
    PhotoAngle.SIDE_LEFT -> R.string.adcar_guide_side_left_title
    PhotoAngle.DASHBOARD -> R.string.adcar_guide_dashboard_title
    PhotoAngle.FRONT_SEATS -> R.string.adcar_guide_front_seats_title
    PhotoAngle.REAR_SEATS -> R.string.adcar_guide_rear_seats_title
    PhotoAngle.TRUNK -> R.string.adcar_guide_trunk_title
    PhotoAngle.ENGINE -> R.string.angle_engine
    PhotoAngle.CARGO -> R.string.angle_cargo
    PhotoAngle.DETAILS -> R.string.angle_details
}

val PhotoAngle.tipRes get() = when (this) {
    PhotoAngle.FRONT_LEFT -> R.string.adcar_guide_front_left_hint
    PhotoAngle.FRONT -> R.string.adcar_guide_front_hint
    PhotoAngle.FRONT_RIGHT -> R.string.adcar_guide_front_right_hint
    PhotoAngle.SIDE_RIGHT -> R.string.adcar_guide_side_right_hint
    PhotoAngle.REAR_RIGHT -> R.string.adcar_guide_rear_right_hint
    PhotoAngle.REAR -> R.string.adcar_guide_rear_hint
    PhotoAngle.REAR_LEFT -> R.string.adcar_guide_rear_left_hint
    PhotoAngle.SIDE_LEFT -> R.string.adcar_guide_side_left_hint
    PhotoAngle.DASHBOARD -> R.string.adcar_guide_dashboard_hint
    PhotoAngle.FRONT_SEATS -> R.string.adcar_guide_front_seats_hint
    PhotoAngle.REAR_SEATS -> R.string.adcar_guide_rear_seats_hint
    PhotoAngle.TRUNK -> R.string.adcar_guide_trunk_hint
    PhotoAngle.ENGINE -> R.string.angle_engine_tip
    PhotoAngle.CARGO -> R.string.angle_cargo_tip
    PhotoAngle.DETAILS -> R.string.angle_details_tip
}

/** Ilustração do kit AdCar-Guia-Fotos (SUV genérico) — só para carro; demais tipos/ângulos usam o diagrama. */
private val PhotoAngle.carIllustration: Int? get() = when (this) {
    PhotoAngle.FRONT_LEFT -> R.drawable.adcar_guide_front_left
    PhotoAngle.FRONT -> R.drawable.adcar_guide_front
    PhotoAngle.FRONT_RIGHT -> R.drawable.adcar_guide_front_right
    PhotoAngle.SIDE_RIGHT -> R.drawable.adcar_guide_side_right
    PhotoAngle.REAR_RIGHT -> R.drawable.adcar_guide_rear_right
    PhotoAngle.REAR -> R.drawable.adcar_guide_rear
    PhotoAngle.REAR_LEFT -> R.drawable.adcar_guide_rear_left
    PhotoAngle.SIDE_LEFT -> R.drawable.adcar_guide_side_left
    PhotoAngle.DASHBOARD -> R.drawable.adcar_guide_dashboard
    PhotoAngle.FRONT_SEATS -> R.drawable.adcar_guide_front_seats
    PhotoAngle.REAR_SEATS -> R.drawable.adcar_guide_rear_seats
    PhotoAngle.TRUNK -> R.drawable.adcar_guide_trunk
    else -> null
}

/**
 * Referência visual do ângulo (só orientação: nunca entra na foto exportada nem serve de máscara). Decorativa: o
 * título do ângulo é lido junto, então sem contentDescription.
 */
@Composable
fun AngleArt(angle: PhotoAngle, type: VehicleType, modifier: Modifier = Modifier, onDark: Boolean = false) {
    val res = angle.carIllustration
    if (type == VehicleType.CAR && res != null) {
        Image(painterResource(res), contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
    } else {
        AngleDiagram(
            angle, type, modifier,
            vehicle = if (onDark) Color(0xFFCFD7E3) else MaterialTheme.colorScheme.outline,
            accent = if (onDark) Color(0xFF9AB4FF) else MaterialTheme.colorScheme.primary,
        )
    }
}

val VehicleType.typeLabelRes get() = when (this) {
    VehicleType.CAR -> R.string.type_car
    VehicleType.MOTORCYCLE -> R.string.type_motorcycle
    VehicleType.TRUCK -> R.string.type_truck
    VehicleType.VAN -> R.string.type_van
}

/**
 * Diagrama do ângulo visto de cima: contorno do veículo (frente para cima), ponto onde a pessoa fica e seta para
 * onde mira. Sem texto (funciona em qualquer idioma); a descrição acessível vem do rótulo do ângulo.
 */
@Composable
fun AngleDiagram(angle: PhotoAngle, type: VehicleType, modifier: Modifier = Modifier, vehicle: Color, accent: Color) {
    Canvas(modifier) {
        drawVehicle(type, vehicle)
        // Margem de 8%: o ponto da câmera nas bordas (motor, porta-malas) não é cortado.
        fun map(x: Float, y: Float) = Offset((0.08f + x * 0.84f) * size.width, (0.08f + y * 0.84f) * size.height)
        val v = angle.viewpoint(type)
        val cam = map(v[0], v[1])
        val aim = map(v[2], v[3])
        val stroke = size.minDimension * 0.045f
        // Seta da câmera até o ponto mirado; ponta proporcional ao comprimento (setas curtas não viram borrão).
        drawLine(accent, cam, aim, strokeWidth = stroke, cap = StrokeCap.Round)
        val a = atan2(aim.y - cam.y, aim.x - cam.x)
        val len = kotlin.math.hypot(aim.x - cam.x, aim.y - cam.y)
        val head = minOf(size.minDimension * 0.12f, len * 0.45f)
        for (d in listOf(2.6f, -2.6f)) {
            drawLine(accent, aim, Offset(aim.x + head * cos(a + d), aim.y + head * sin(a + d)), strokeWidth = stroke, cap = StrokeCap.Round)
        }
        drawCircle(accent, radius = size.minDimension * 0.06f, center = cam)
        if (angle.inside) drawCircle(Color.White, radius = size.minDimension * 0.025f, center = cam)
    }
}

/**
 * Silhueta do veículo vista de cima (frente para cima), em coordenadas normalizadas do diagrama (mesma margem de 8%
 * dos pontos de câmera). Carroceria com preenchimento suave + contorno, vidros mais escuros e rodas sólidas.
 */
private fun DrawScope.drawVehicle(type: VehicleType, color: Color) {
    fun px(x: Float) = (0.08f + x * 0.84f) * size.width
    fun py(y: Float) = (0.08f + y * 0.84f) * size.height
    fun rect(l: Float, t: Float, r: Float, b: Float) = Rect(px(l), py(t), px(r), py(b))
    val line = size.minDimension * 0.028f
    val body = color.copy(alpha = 0.14f)
    val glass = color.copy(alpha = 0.55f)

    /** Retângulo com cantos diferentes em cima (frente) e embaixo (traseira). */
    fun shell(l: Float, t: Float, r: Float, b: Float, front: Float, rear: Float) {
        val rr = rect(l, t, r, b)
        val f = CornerRadius(rr.width * front, rr.width * front * 1.1f)
        val k = CornerRadius(rr.width * rear, rr.width * rear)
        val path = Path().apply { addRoundRect(RoundRect(rr, f, f, k, k)) }
        drawPath(path, body)
        drawPath(path, color, style = Stroke(width = line))
    }
    fun wheel(l: Float, t: Float, r: Float, b: Float) {
        val rr = rect(l, t, r, b)
        drawRoundRect(color, rr.topLeft, rr.size, CornerRadius(rr.width * 0.4f))
    }
    fun pane(vararg pts: Float) {
        val path = Path().apply {
            moveTo(px(pts[0]), py(pts[1]))
            for (k in 2 until pts.size step 2) lineTo(px(pts[k]), py(pts[k + 1]))
            close()
        }
        drawPath(path, glass)
    }

    when (type) {
        VehicleType.CAR -> {
            wheel(0.285f, 0.22f, 0.335f, 0.34f); wheel(0.665f, 0.22f, 0.715f, 0.34f)
            wheel(0.285f, 0.65f, 0.335f, 0.77f); wheel(0.665f, 0.65f, 0.715f, 0.77f)
            shell(0.32f, 0.14f, 0.68f, 0.86f, front = 0.32f, rear = 0.2f)
            pane(0.375f, 0.40f, 0.625f, 0.40f, 0.595f, 0.30f, 0.405f, 0.30f)      // para-brisa
            pane(0.39f, 0.69f, 0.61f, 0.69f, 0.625f, 0.76f, 0.375f, 0.76f)      // vidro traseiro
            // Retrovisores.
            drawOval(color, rect(0.285f, 0.375f, 0.325f, 0.405f).topLeft, rect(0.285f, 0.375f, 0.325f, 0.405f).size)
            drawOval(color, rect(0.675f, 0.375f, 0.715f, 0.405f).topLeft, rect(0.675f, 0.375f, 0.715f, 0.405f).size)
        }
        VehicleType.MOTORCYCLE -> {
            wheel(0.46f, 0.10f, 0.54f, 0.30f); wheel(0.46f, 0.70f, 0.54f, 0.90f)
            shell(0.43f, 0.28f, 0.57f, 0.72f, front = 0.45f, rear = 0.35f)
            val seat = rect(0.45f, 0.48f, 0.55f, 0.66f)
            drawRoundRect(glass, seat.topLeft, seat.size, CornerRadius(seat.width * 0.4f))
            // Guidão com manoplas.
            drawLine(color, Offset(px(0.33f), py(0.30f)), Offset(px(0.67f), py(0.30f)), strokeWidth = line * 1.2f, cap = StrokeCap.Round)
            drawCircle(color, line * 1.4f, Offset(px(0.33f), py(0.30f)))
            drawCircle(color, line * 1.4f, Offset(px(0.67f), py(0.30f)))
        }
        VehicleType.TRUCK -> {
            wheel(0.29f, 0.12f, 0.34f, 0.22f); wheel(0.66f, 0.12f, 0.71f, 0.22f)
            wheel(0.29f, 0.62f, 0.34f, 0.72f); wheel(0.66f, 0.62f, 0.71f, 0.72f)
            wheel(0.29f, 0.76f, 0.34f, 0.86f); wheel(0.66f, 0.76f, 0.71f, 0.86f)
            shell(0.33f, 0.06f, 0.67f, 0.28f, front = 0.22f, rear = 0.06f)    // cabine
            pane(0.37f, 0.16f, 0.63f, 0.16f, 0.61f, 0.10f, 0.39f, 0.10f)
            shell(0.31f, 0.31f, 0.69f, 0.94f, front = 0.04f, rear = 0.04f)    // carroceria/baú
        }
        VehicleType.VAN -> {
            wheel(0.285f, 0.20f, 0.335f, 0.32f); wheel(0.665f, 0.20f, 0.715f, 0.32f)
            wheel(0.285f, 0.68f, 0.335f, 0.80f); wheel(0.665f, 0.68f, 0.715f, 0.80f)
            shell(0.32f, 0.10f, 0.68f, 0.90f, front = 0.24f, rear = 0.06f)
            pane(0.37f, 0.28f, 0.63f, 0.28f, 0.60f, 0.19f, 0.40f, 0.19f)
            // Divisão das portas traseiras.
            drawLine(color, Offset(px(0.5f), py(0.80f)), Offset(px(0.5f), py(0.90f)), strokeWidth = line)
        }
    }
}

private val CheckGreen = Color(0xFF1E8E4F)

/**
 * Cartão da captura guiada (mockup do kit): progresso das recomendadas, ângulo atual com ilustração, título e
 * instrução, "Fotografar" (ou "Refazer") e "Pular este ângulo". Sem ângulo pendente: estado de concluído.
 */
@Composable
fun GuidedCaptureCard(
    type: VehicleType,
    current: PhotoAngle?,
    progress: Int,
    total: Int,
    currentCaptured: Boolean,
    enabled: Boolean,
    onShoot: (PhotoAngle) -> Unit,
    onSkip: (PhotoAngle) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.guide_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.guide_progress, progress, total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LinearProgressIndicator(
                progress = { progress / total.toFloat() },
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            if (current == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, null, tint = CheckGreen, modifier = Modifier.size(28.dp))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(R.string.guide_done_title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.guide_done_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                return@Column
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.width(128.dp).aspectRatio(1.25f).clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) { AngleArt(current, type, Modifier.fillMaxSize().padding(6.dp)) }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(current.labelRes), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(current.tipRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Button(onClick = { onShoot(current) }, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp))
                Text(stringResource(if (currentCaptured) R.string.guide_retake else R.string.guide_shoot), modifier = Modifier.padding(start = 8.dp))
            }
            if (!currentCaptured) {
                TextButton(onClick = { onSkip(current) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.guide_skip), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Estado de um ângulo no roteiro. */
enum class RouteState { PENDING, DONE, SKIPPED }

/**
 * Item do roteiro: ilustração enquanto pendente; a foto real (já mascarada) com selo verde depois de fotografada;
 * esmaecido quando pulado. Tocar seleciona o ângulo no cartão (fotografar, refazer ou retomar um pulado).
 */
@Composable
fun RouteItem(
    angle: PhotoAngle,
    type: VehicleType,
    state: RouteState,
    selected: Boolean,
    onClick: () -> Unit,
    photo: @Composable (Modifier) -> Unit,
) {
    val label = stringResource(angle.labelRes)
    val status = when (state) {
        RouteState.DONE -> stringResource(R.string.guide_done_badge)
        RouteState.SKIPPED -> stringResource(R.string.guide_skipped)
        RouteState.PENDING -> ""
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.width(104.dp).clip(shape).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { role = Role.Tab; this.selected = selected; contentDescription = listOf(label, status).filter { it.isNotEmpty() }.joinToString(", ") },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.25f).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
                .alpha(if (state == RouteState.SKIPPED) 0.45f else 1f),
            contentAlignment = Alignment.Center,
        ) {
            if (state == RouteState.DONE) photo(Modifier.fillMaxSize()) else AngleArt(angle, type, Modifier.fillMaxSize().padding(6.dp))
            if (state == RouteState.DONE) {
                Icon(
                    Icons.Filled.CheckCircle, null, tint = CheckGreen,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).background(Color.White, CircleShape),
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        if (state == RouteState.SKIPPED) Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ângulos opcionais: um toque abre a câmera já com o ângulo; os que já têm foto mostram o selo verde. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OptionalAngles(angles: List<PhotoAngle>, captured: Set<PhotoAngle>, enabled: Boolean, onShoot: (PhotoAngle) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        angles.forEach { a ->
            val done = a in captured
            androidx.compose.material3.AssistChip(
                onClick = { onShoot(a) },
                enabled = enabled || done,
                label = { Text(stringResource(a.labelRes)) },
                leadingIcon = {
                    if (done) Icon(Icons.Filled.CheckCircle, null, tint = CheckGreen, modifier = Modifier.size(18.dp))
                    else Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(18.dp))
                },
            )
        }
    }
}

/** Dica na câmera: ilustração do ângulo, título, instrução, progresso e "Pular" (para recomendadas pendentes). */
@Composable
fun CameraGuideHint(type: VehicleType, angle: PhotoAngle?, progressText: String?, onSkip: (() -> Unit)?) {
    Column(Modifier.background(Color(0xD9141B26), RoundedCornerShape(16.dp)).padding(10.dp)) {
        if (angle == null) {
            Text(stringResource(R.string.guide_extra), color = Color.White, style = MaterialTheme.typography.labelLarge)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(96.dp).aspectRatio(1.25f).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF6F8FA))) {
                AngleArt(angle, type, Modifier.fillMaxSize().padding(4.dp))
            }
            Column(Modifier.padding(start = 10.dp)) {
                progressText?.let { Text(it, color = Color(0xFF9AB4FF), style = MaterialTheme.typography.labelSmall) }
                Text(stringResource(angle.labelRes), color = Color.White, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(angle.tipRes), color = Color(0xFFE4E9EF), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onSkip != null) {
            TextButton(onClick = onSkip, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.guide_skip), color = Color.White)
            }
        }
    }
}
