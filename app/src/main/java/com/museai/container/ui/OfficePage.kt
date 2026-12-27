package com.museai.container.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.museai.container.TokenReset
import com.museai.container.tr
import kotlin.math.PI
import kotlin.math.sin

/** What an account is doing at its desk. Every value comes from data the app already has. */
enum class DeskMood { WORKING, ASKING, NEWS, READY, ASLEEP }

data class DeskState(val mood: DeskMood, val note: String)

fun deskState(account: MuseAccount, isAnswering: Boolean, nowMs: Long): DeskState = when {
    account.sessionExpired -> DeskState(DeskMood.ASLEEP, tr("Perlu login ulang", "Sign in again"))
    isAnswering -> DeskState(DeskMood.WORKING, tr("Menjawab di Grup", "Answering in Group"))
    account.pendingApprovalsCount > 0 -> DeskState(DeskMood.ASKING, tr("Butuh izin kamu", "Needs your approval"))
    account.unreadCount > 0 ->
        DeskState(DeskMood.NEWS, tr("${account.unreadCount} balasan baru", "${account.unreadCount} new replies"))
    TokenReset.hasPassed(account, nowMs) -> DeskState(DeskMood.READY, tr("Token sudah reset", "Tokens have reset"))
    account.weeklyLeft == 0 -> DeskState(DeskMood.ASLEEP, tr("Token habis", "Out of tokens"))
    account.weeklyLeft != null ->
        DeskState(DeskMood.READY, tr("Siap, token ${account.weeklyLeft}%", "Ready, ${account.weeklyLeft}% left"))
    account.status == AccountStatus.NEW -> DeskState(DeskMood.ASLEEP, tr("Belum dibuka", "Not opened yet"))
    else -> DeskState(DeskMood.READY, tr("Siap", "Ready"))
}

private class OfficeColors(dark: Boolean) {
    val wall = if (dark) Color(0xFF262A31) else Color(0xFFDFE5EA)
    val skirting = if (dark) Color(0xFF2F343D) else Color(0xFFD2D9E0)
    val floor = if (dark) Color(0xFF1B1E23) else Color(0xFFEFE7DB)
    val board = if (dark) Color(0xFF22262C) else Color(0xFFE6DCCD)
    val top = if (dark) Color(0xFF4A4F59) else Color(0xFFE2C9A6)
    val front = if (dark) Color(0xFF3B4049) else Color(0xFFCFB18A)
    val leg = if (dark) Color(0xFF2D3138) else Color(0xFFB4956D)
    val laptop = if (dark) Color(0xFF8D95A3) else Color(0xFF59606D)
    val laptopBase = if (dark) Color(0xFFA9B0BC) else Color(0xFF444A55)
    val mug = if (dark) Color(0xFFDFE1E6) else Color.White
    val bubble = if (dark) Color(0xFF34383F) else Color.White
    val frame = if (dark) Color(0xFF4A4F59) else Color.White
    val skyTop = if (dark) Color(0xFF16233F) else Color(0xFF9FD0F2)
    val skyBottom = if (dark) Color(0xFF2B3D66) else Color(0xFFDFF0FA)
    val city = if (dark) Color(0xFF0F1830) else Color(0xFF7FA9C4)
    val sun = if (dark) Color(0xFFF3EFDC) else Color(0xFFFFD66B)
}

/**
 * The accounts as colleagues. It exists only while it is on screen, and it asks for frames only when
 * somebody in it is moving; an office of idle desks costs nothing after the first draw.
 */
@Composable
fun OfficeView(
    accounts: List<MuseAccount>,
    answeringIds: Set<String>,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
    nowMs: Long = System.currentTimeMillis()
) {
    val dark = MuseColors.isDark
    val colors = remember(dark) { OfficeColors(dark) }
    val desks = accounts.map { it to deskState(it, it.id in answeringIds, nowMs) }
    val clock = if (desks.any { it.second.mood in MOVING }) rememberClock() else null
    // The last seat is always free, so there is a place to add someone.
    val rows = (desks + null).chunked(2)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(key = "wall") { OfficeWall(colors, accounts.sumOf { it.scheduledTasks.size }) }
        itemsIndexed(rows, key = { index, _ -> index }) { index, row ->
            val last = index == rows.lastIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(if (last) RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp) else RoundedCornerShape(0.dp))
                    .background(colors.floor)
                    .drawBehind {
                        var y = 42.dp.toPx()
                        while (y < size.height) {
                            drawLine(colors.board, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
                            y += 44.dp.toPx()
                        }
                    }
                    .padding(bottom = if (last) 12.dp else 0.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                row.forEach { seat ->
                    if (seat == null) {
                        Desk(colors, null, null, null, tr("Meja kosong", "Empty desk"), tr("Tambah akun", "Add account"), onAddAccount, Modifier.weight(1f))
                    } else {
                        val (account, state) = seat
                        Desk(
                            colors, account, state, clock.takeIf { state.mood in MOVING },
                            account.label, state.note, { onOpenAccount(account) }, Modifier.weight(1f)
                        )
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

private val MOVING = setOf(DeskMood.WORKING, DeskMood.ASKING)

@Composable
private fun rememberClock(): State<Float> = rememberInfiniteTransition(label = "office").animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(1_500, easing = LinearEasing), RepeatMode.Restart),
    label = "clock"
)

@Composable
private fun OfficeWall(colors: OfficeColors, scheduled: Int) {
    val dark = MuseColors.isDark
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(colors.wall)
            .drawBehind {
                drawRect(colors.skirting, Offset(0f, size.height - 8.dp.toPx()), Size(size.width, 8.dp.toPx()))
            }
            .padding(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Canvas(Modifier.size(width = 150.dp, height = 78.dp)) {
            scale(density, Offset.Zero) { drawWindow(colors, dark) }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.bubble)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(tr("Tugas terjadwal", "Scheduled tasks"), style = MaterialTheme.typography.bodySmall, color = MuseColors.TextSecondary)
            Text(
                if (scheduled == 0) tr("Belum ada", "None yet") else tr("$scheduled tugas", "$scheduled tasks"),
                style = MaterialTheme.typography.titleMedium,
                color = MuseColors.TextPrimary
            )
        }
    }
}

@Composable
private fun Desk(
    colors: OfficeColors,
    account: MuseAccount?,
    state: DeskState?,
    clock: State<Float>?,
    title: String,
    note: String,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.typography.labelMedium
    val asking = tr("Izin?", "OK?")
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(142.dp)
        ) {
            // All shapes below are in dp around the middle of the desk top.
            translate(size.width / 2f, 88.dp.toPx()) {
                scale(density, Offset.Zero) {
                    drawOval(Color.Black.copy(alpha = 0.10f), Offset(-72f, 42f), Size(144f, 12f))
                    if (account != null && state != null) {
                        // Reading the clock here keeps the movement in the draw phase only.
                        val time = clock?.value ?: 0f
                        drawPerson(account.accentColor, state.mood, time)
                        drawDesk(colors, lit = state.mood != DeskMood.ASLEEP)
                        drawMood(colors, state.mood, time)
                    } else {
                        drawDesk(colors, lit = false)
                        drawCircle(colors.bubble, 19f, Offset(0f, -44f))
                        val ink = MuseColors.TextPrimary
                        drawLine(ink, Offset(-8f, -44f), Offset(8f, -44f), 3f, StrokeCap.Round)
                        drawLine(ink, Offset(0f, -52f), Offset(0f, -36f), 3f, StrokeCap.Round)
                    }
                }
                when (state?.mood) {
                    DeskMood.NEWS -> speech(measurer, base, "${account?.unreadCount ?: 0}", 36f, MuseColors.StatusDanger, MuseColors.InkOnDanger)
                    DeskMood.ASKING -> speech(measurer, base, asking, -24f, colors.bubble, MuseColors.TextPrimary)
                    else -> Unit
                }
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MuseColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = MuseColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

private fun DrawScope.drawPerson(color: Color, mood: DeskMood, time: Float) {
    if (mood == DeskMood.ASKING) {
        val sway = sin(time * 2 * PI).toFloat() * 5f
        drawLine(color, Offset(20f, -14f), Offset(37f + sway, -50f), 11f, StrokeCap.Round)
    }
    val body = Path().apply {
        moveTo(-25f, -31f)
        arcTo(androidx.compose.ui.geometry.Rect(-25f, -56f, 25f, -6f), 180f, 180f, false)
        lineTo(25f, 0f)
        lineTo(-19f, 0f)
        quadraticTo(-25f, 0f, -25f, -6f)
        close()
    }
    drawPath(body, color)
    if (mood == DeskMood.ASLEEP) {
        for (x in listOf(-14f, 4f)) {
            val lid = Path().apply { moveTo(x, -28f); quadraticTo(x + 5f, -23f, x + 10f, -28f) }
            drawPath(lid, Color.White, style = Stroke(3f, cap = StrokeCap.Round))
        }
        return
    }
    val lookX = if (mood == DeskMood.WORKING) sin(time * 2 * PI).toFloat() * 2f else 0f
    val lookY = if (mood == DeskMood.WORKING) 2.4f else -0.6f
    for (x in listOf(-9f, 9f)) {
        drawCircle(Color.White, 6f, Offset(x, -30f))
        drawCircle(Color(0xFF1B1D21), 2.7f, Offset(x + lookX, -30f + lookY))
    }
}

private fun DrawScope.drawDesk(c: OfficeColors, lit: Boolean) {
    roundRect(c.laptop, -20f, -21f, 40f, 25f, 4f)
    drawCircle(if (lit) Color.White else Color.Black.copy(alpha = 0.3f), 3f, Offset(0f, -9f))
    roundRect(c.laptopBase, -26f, 2f, 52f, 4f, 2f)
    roundRect(c.top, -66f, 6f, 132f, 11f, 5f)
    drawRect(c.front, Offset(-60f, 17f), Size(120f, 20f))
    drawRect(c.leg, Offset(-58f, 37f), Size(7f, 11f))
    drawRect(c.leg, Offset(51f, 37f), Size(7f, 11f))
    roundRect(c.mug, 38f, -7f, 13f, 13f, 3f)
    drawCircle(c.mug, 3.5f, Offset(52.5f, -0.5f), style = Stroke(2.4f))
    val leaf = Color(0xFF3D9A63)
    drawPath(Path().apply { moveTo(-49f, -7f); quadraticTo(-61f, -14f, -57f, -26f); quadraticTo(-47f, -21f, -49f, -7f); close() }, leaf)
    drawPath(Path().apply { moveTo(-48f, -7f); quadraticTo(-49f, -22f, -39f, -27f); quadraticTo(-35f, -15f, -48f, -7f); close() }, leaf)
    drawPath(Path().apply { moveTo(-56f, -8f); lineTo(-41f, -8f); lineTo(-43.5f, 6f); lineTo(-53.5f, 6f); close() }, Color(0xFFD77A4F))
}

private fun DrawScope.drawMood(c: OfficeColors, mood: DeskMood, time: Float) {
    if (mood == DeskMood.WORKING) {
        roundRect(c.bubble, 10f, -86f, 48f, 26f, 13f)
        drawPath(Path().apply { moveTo(27f, -61f); lineTo(37f, -61f); lineTo(32f, -54f); close() }, c.bubble)
        for (i in 0..2) {
            val wave = (sin((time - i * 0.16f) * 2 * PI).toFloat() + 1f) / 2f
            drawCircle(MuseColors.TextPrimary.copy(alpha = 0.3f + 0.7f * wave), 3.4f, Offset(23f + i * 11f, -73f - wave * 2f))
        }
    }
    if (mood == DeskMood.ASLEEP) {
        for ((x, y, s) in listOf(Triple(24f, -62f, 8f), Triple(37f, -76f, 11f))) {
            val z = Path().apply { moveTo(x, y); lineTo(x + s, y); lineTo(x, y + s); lineTo(x + s, y + s) }
            drawPath(z, MuseColors.TextSecondary, style = Stroke(2.4f, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.speech(measurer: TextMeasurer, base: TextStyle, text: String, centerX: Float, fill: Color, ink: Color) {
    val laid = measurer.measure(text, base.copy(color = ink, fontWeight = FontWeight.Bold, fontSize = 13.sp))
    val x = centerX.dp.toPx()
    val height = maxOf(26.dp.toPx(), laid.size.height + 6.dp.toPx())
    val width = maxOf(height, laid.size.width + 22.dp.toPx())
    val bottom = (-62).dp.toPx()
    drawRoundRect(fill, Offset(x - width / 2, bottom - height), Size(width, height), CornerRadius(height / 2))
    drawPath(
        Path().apply {
            moveTo(x - 5.dp.toPx(), bottom - 1f)
            lineTo(x + 5.dp.toPx(), bottom - 1f)
            lineTo(x, bottom + 6.dp.toPx())
            close()
        },
        fill
    )
    drawText(laid, topLeft = Offset(x - laid.size.width / 2f, bottom - height / 2 - laid.size.height / 2f))
}

private fun DrawScope.drawWindow(c: OfficeColors, dark: Boolean) {
    drawRoundRect(Brush.verticalGradient(listOf(c.skyTop, c.skyBottom), 0f, 78f), size = Size(150f, 78f), cornerRadius = CornerRadius(8f))
    drawCircle(c.sun, if (dark) 8f else 10f, Offset(122f, 20f))
    val roofs = listOf(52f to 18f, 38f to 20f, 56f to 14f, 30f to 22f, 60f to 16f, 44f to 24f, 58f to 14f, 40f to 22f)
    var x = 0f
    roofs.forEach { (top, width) ->
        drawRect(c.city, Offset(x, top), Size(width, 78f - top))
        x += width
    }
    if (dark) {
        listOf(24f to 46f, 30f to 56f, 58f to 38f, 66f to 48f, 96f to 52f, 104f to 62f, 134f to 50f).forEach { (wx, wy) ->
            drawRect(Color(0xFFFFD98A), Offset(wx, wy), Size(4f, 5f))
        }
    }
    drawRoundRect(c.frame, size = Size(150f, 78f), cornerRadius = CornerRadius(8f), style = Stroke(5f))
    drawLine(c.frame, Offset(75f, 0f), Offset(75f, 78f), 4f)
}

private fun DrawScope.roundRect(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
