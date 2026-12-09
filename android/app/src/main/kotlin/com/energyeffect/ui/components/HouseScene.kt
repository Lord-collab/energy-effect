package com.energyeffect.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bathtub
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.energyeffect.ui.theme.EcoColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class RoomStatus { Good, Watch, Hot }

data class HouseRoom(
    val code: String,
    val title: String,
    val value: String,
    val detail: String,
    val status: RoomStatus,
)

private data class Plan(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

private val ROOM_PLANS = mapOf(
    "ROOM_KITCHEN" to Plan(0f, 0f, 46f, 34f),
    "ROOM_KIDS" to Plan(0f, 36f, 46f, 60f),
    "ROOM_BATHROOM" to Plan(0f, 62f, 22f, 84f),
    "ROOM_UTILITY" to Plan(24f, 62f, 46f, 84f),
    "ROOM_BEDROOM" to Plan(48f, 0f, 84f, 30f),
    "ROOM_OFFICE" to Plan(86f, 0f, 120f, 30f),
    "ROOM_LIVING" to Plan(48f, 32f, 120f, 60f),
    "ROOM_HALLWAY" to Plan(48f, 62f, 120f, 84f),
)

private val ROOM_ICONS = mapOf(
    "ROOM_KITCHEN" to Icons.Rounded.Kitchen,
    "ROOM_KIDS" to Icons.Rounded.ChildCare,
    "ROOM_BATHROOM" to Icons.Rounded.Bathtub,
    "ROOM_UTILITY" to Icons.Rounded.LocalLaundryService,
    "ROOM_BEDROOM" to Icons.Rounded.Bed,
    "ROOM_OFFICE" to Icons.Rounded.Chair,
    "ROOM_LIVING" to Icons.Rounded.Weekend,
    "ROOM_HALLWAY" to Icons.Rounded.DoorFront,
)

private val WALLS = listOf(
    Plan(0f, 0f, 120f, 3f),
    Plan(0f, 81f, 120f, 84f),
    Plan(0f, 0f, 3f, 84f),
    Plan(117f, 0f, 120f, 84f),
    Plan(46f, 0f, 48f, 84f),
    Plan(0f, 34f, 46f, 36f),
    Plan(0f, 60f, 46f, 62f),
    Plan(22f, 62f, 24f, 84f),
    Plan(48f, 30f, 120f, 32f),
    Plan(48f, 60f, 120f, 62f),
    Plan(84f, 0f, 86f, 30f),
)

private val FURNITURE = listOf(
    Plan(4f, 4f, 40f, 12f) to 9f,
    Plan(6f, 40f, 26f, 56f) to 7f,
    Plan(4f, 66f, 18f, 80f) to 7f,
    Plan(28f, 66f, 40f, 78f) to 9f,
    Plan(52f, 6f, 80f, 26f) to 7f,
    Plan(90f, 4f, 114f, 14f) to 7f,
    Plan(52f, 48f, 96f, 56f) to 9f,
    Plan(78f, 38f, 96f, 46f) to 5f,
    Plan(52f, 66f, 70f, 78f) to 9f,
)

// Низкие «срезанные» стены: при высоте больше глубины комнаты передняя
// стена прячет пол за собой, и в изометрии виден только ближний ряд.
private const val WALL_H = 7f
private const val SLAB_DEPTH = 8f

private const val SCENE_W = 224f
private const val SCENE_H = 132f
private const val OFF_X = 96f
private const val OFF_Y = 26f

// Дом — тёплая песочная миниатюра на тёмном фоне: как макет под лампой.
// Цвет состояния комнаты ложится полупрозрачным слоем и даёт пастель.
private val FLOOR_BASE = Color(0xFFD9C9AE)
private val WALL_TOP = Color(0xFFF4ECDC)
private val WALL_SIDE_X = Color(0xFFC9B79C)
private val WALL_SIDE_Y = Color(0xFFB5A288)
private val FURN_TOP = Color(0xFFB98F72)
private val FURN_SIDE = Color(0xFF8E6A52)
private val SLAB_TOP = Color(0xFF4A3D3A)
private val SLAB_SIDE_X = Color(0xFF2B2226)
private val SLAB_SIDE_Y = Color(0xFF342A2D)

fun RoomStatus.tint(): Color = when (this) {
    RoomStatus.Good -> EcoColors.Emerald
    RoomStatus.Watch -> EcoColors.Amber
    RoomStatus.Hot -> EcoColors.Danger
}

fun applianceWord(count: Int): String {
    val word = when {
        count % 10 == 1 && count % 100 != 11 -> "прибор"
        count % 10 in 2..4 && count % 100 !in 12..14 -> "прибора"
        else -> "приборов"
    }
    return "$count $word"
}

private data class BoxSpec(
    val plan: Plan,
    val z0: Float,
    val z1: Float,
    val top: Color,
    val sideX: Color,
    val sideY: Color,
)

/** Длинную стену режем на куски, иначе в изометрии она перекрывает ближнюю мебель. */
private fun Plan.split(step: Float = 12f): List<Plan> {
    val w = x2 - x1
    val h = y2 - y1
    return if (w >= h) {
        val n = max(1, ceil(w / step).toInt())
        val seg = w / n
        (0 until n).map { i ->
            val a = x1 + i * seg
            Plan(a, y1, min(a + seg + 0.2f, x2 + 0.2f), y2)
        }
    } else {
        val n = max(1, ceil(h / step).toInt())
        val seg = h / n
        (0 until n).map { i ->
            val a = y1 + i * seg
            Plan(x1, a, x2, min(a + seg + 0.2f, y2 + 0.2f))
        }
    }
}

private val SOLID_BOXES: List<BoxSpec> = run {
    val walls = WALLS.flatMap { it.split() }
        .map { BoxSpec(it, 0f, WALL_H, WALL_TOP, WALL_SIDE_X, WALL_SIDE_Y) }
    val furniture = FURNITURE.map { (plan, height) ->
        BoxSpec(plan, 0f, height, FURN_TOP, FURN_SIDE, FURN_SIDE)
    }
    (walls + furniture).sortedBy { it.plan.x2 + it.plan.y2 }
}

private fun DrawScope.quad(a: Offset, b: Offset, c: Offset, d: Offset, color: Color) {
    val path = Path().apply {
        moveTo(a.x, a.y)
        lineTo(b.x, b.y)
        lineTo(c.x, c.y)
        lineTo(d.x, d.y)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawBox(box: BoxSpec, project: (Float, Float, Float) -> Offset) {
    val p = box.plan
    quad(
        project(p.x2, p.y1, box.z0), project(p.x2, p.y2, box.z0),
        project(p.x2, p.y2, box.z1), project(p.x2, p.y1, box.z1),
        box.sideX,
    )
    quad(
        project(p.x1, p.y2, box.z0), project(p.x2, p.y2, box.z0),
        project(p.x2, p.y2, box.z1), project(p.x1, p.y2, box.z1),
        box.sideY,
    )
    quad(
        project(p.x1, p.y1, box.z1), project(p.x2, p.y1, box.z1),
        project(p.x2, p.y2, box.z1), project(p.x1, p.y2, box.z1),
        box.top,
    )
}

/** Вместо размытой тени — радиальный градиент: дом «стоит под лампой». */
private fun DrawScope.houseGlow(project: (Float, Float, Float) -> Offset, scale: Float) {
    val center = project(60f, 43f, -SLAB_DEPTH)
    val width = 260f * scale
    val height = 130f * scale
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFC27A).copy(alpha = 0.16f), Color.Transparent),
            center = center,
            radius = width / 2f,
        ),
        topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
        size = Size(width, height),
    )
}

private fun floorPolygon(plan: Plan, project: (Float, Float, Float) -> Offset): List<Offset> =
    listOf(
        project(plan.x1, plan.y1, 0f),
        project(plan.x2, plan.y1, 0f),
        project(plan.x2, plan.y2, 0f),
        project(plan.x1, plan.y2, 0f),
    )

private fun List<Offset>.containsPoint(point: Offset): Boolean {
    var inside = false
    var j = lastIndex
    forEachIndexed { i, a ->
        val b = this[j]
        if ((a.y > point.y) != (b.y > point.y) &&
            point.x < (b.x - a.x) * (point.y - a.y) / (b.y - a.y) + a.x
        ) {
            inside = !inside
        }
        j = i
    }
    return inside
}

/** Комната ловится нажатием по полу, поэтому отдельных мелких кнопок нет. */
@Composable
fun HouseScene(
    rooms: List<HouseRoom>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val scale = min(widthPx / SCENE_W, heightPx / SCENE_H)
        val dx = (widthPx - SCENE_W * scale) / 2f
        val dy = (heightPx - SCENE_H * scale) / 2f

        fun project(x: Float, y: Float, z: Float): Offset = Offset(
            dx + (x - y + OFF_X) * scale,
            dy + ((x + y) * 0.5f - z + OFF_Y) * scale,
        )

        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(rooms) {
                    detectTapGestures { tap ->
                        rooms.reversed().firstOrNull { room ->
                            val plan = ROOM_PLANS[room.code] ?: return@firstOrNull false
                            floorPolygon(plan, ::project).containsPoint(tap)
                        }?.let { onSelect(it.code) }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                houseGlow(::project, scale)

                // Плита-основание: даёт дому «толщину» и тень по краям.
                drawBox(
                    BoxSpec(
                        Plan(-2f, -2f, 122f, 86f), -SLAB_DEPTH, 0f,
                        SLAB_TOP, SLAB_SIDE_X, SLAB_SIDE_Y,
                    ),
                    ::project,
                )

                // Полы комнат: базовый цвет плюс подсветка состояния.
                rooms.forEach { room ->
                    val plan = ROOM_PLANS[room.code] ?: return@forEach
                    val poly = floorPolygon(plan, ::project)
                    quad(poly[0], poly[1], poly[2], poly[3], FLOOR_BASE)
                    val tint = room.status.tint()
                    val center = project(
                        (plan.x1 + plan.x2) / 2f,
                        (plan.y1 + plan.y2) / 2f,
                        0f,
                    )
                    // Цвет состояния — «коврик» внутри комнаты, пол остаётся
                    // песочным: иначе соседние зелёные комнаты сливаются.
                    val k = 0.82f
                    val inner = poly.map {
                        Offset(
                            center.x + (it.x - center.x) * k,
                            center.y + (it.y - center.y) * k,
                        )
                    }
                    quad(
                        inner[0], inner[1], inner[2], inner[3],
                        tint.copy(alpha = if (room.code == selected) 0.72f else 0.52f),
                    )
                    val path = Path().apply {
                        moveTo(inner[0].x, inner[0].y)
                        lineTo(inner[1].x, inner[1].y)
                        lineTo(inner[2].x, inner[2].y)
                        lineTo(inner[3].x, inner[3].y)
                        close()
                    }
                    drawPath(
                        path,
                        tint.copy(alpha = 0.9f),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }

                SOLID_BOXES.forEach { drawBox(it, ::project) }

                // Выбранная комната обведена — видно, что сейчас открыто.
                val selectedPlan = rooms.firstOrNull { it.code == selected }
                    ?.let { ROOM_PLANS[it.code] }
                if (selectedPlan != null) {
                    val poly = floorPolygon(selectedPlan, ::project)
                    val path = Path().apply {
                        moveTo(poly[0].x, poly[0].y)
                        lineTo(poly[1].x, poly[1].y)
                        lineTo(poly[2].x, poly[2].y)
                        lineTo(poly[3].x, poly[3].y)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFFFFF3DC).copy(alpha = 0.9f),
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.cornerPathEffect(6f),
                        ),
                    )
                }
            }
        }

        // Иконки комнат: без подписей, подпись — только у выбранной.
        rooms.forEach { room ->
            val plan = ROOM_PLANS[room.code] ?: return@forEach
            val center = project(
                (plan.x1 + plan.x2) / 2f,
                (plan.y1 + plan.y2) / 2f,
                0f,
            )
            Box(
                Modifier
                    .offset { IntOffset(center.x.roundToInt(), center.y.roundToInt()) }
                    .graphicsLayer {
                        translationX = -size.width / 2f
                        // Подпись висит над комнатой, чтобы не закрывать её цвет.
                        translationY = -size.height / 2f -
                            if (room.code == selected) 26.dp.toPx() else 0f
                    },
            ) {
                if (room.code == selected) {
                    RoomTag(room)
                } else {
                    RoomDot(room)
                }
            }
        }
    }
}

@Composable
private fun RoomDot(room: HouseRoom) {
    val tint = room.status.tint()
    Box(
        Modifier
            .clip(CircleShape)
            .background(EcoColors.Surface.copy(alpha = 0.85f))
            .border(1.dp, tint.copy(alpha = 0.5f), CircleShape)
            .padding(5.dp),
    ) {
        Icon(
            imageVector = ROOM_ICONS[room.code] ?: Icons.Rounded.Home,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun RoomTag(room: HouseRoom) {
    val tint = room.status.tint()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(EcoColors.Surface.copy(alpha = 0.96f))
            .border(1.dp, tint, shape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = ROOM_ICONS[room.code] ?: Icons.Rounded.Home,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Column {
            Text(
                room.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = EcoColors.TextPrimary,
                maxLines = 1,
            )
            Text(
                room.value,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
            )
        }
    }
}
