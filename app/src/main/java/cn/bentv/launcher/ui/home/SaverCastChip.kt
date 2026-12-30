package cn.bentv.launcher.ui.home

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import cn.bentv.launcher.cast.CastBeacon
import cn.bentv.launcher.cast.CastDevice
import cn.bentv.launcher.settings.AerialSettings
import cn.bentv.launcher.system.DiagLog
import cn.bentv.launcher.ui.components.diagLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import kotlin.math.roundToInt

/** From the right edge as Home's top row sits its pill: the grid's margin (56 dp) less 14. */
private val ChipEnd = 42.dp

/**
 * The cast chip over a screensaver, in the corner it keeps on Home. Place it in a Box that fills
 * the screen, above the screensaver. The screensaver's clock, when placed on the right, keeps that
 * corner; the chip takes the left one beside it. Either way the pill's top edge lines up with the
 * top of the clock's digits, and follows the clock's drift up and down with it.
 */
@Composable
fun BoxScope.SaverCastChip(device: CastDevice?, now: LocalDateTime) {
    if (device == null) return
    val clockAtEnd = AerialSettings.screensaverClock && AerialSettings.clockRight
    val density = LocalDensity.current
    // Where the clock's digits begin: its top padding plus the cap offset, as the clock draws them.
    val clockTop = SaverClockTop + with(density) { SaverClockStyle.fontSize.toDp() } * CAP_TOP
    val drift = saverDrift(now)
    CastChip(
        device = device,
        modifier = Modifier
            .diagLayer("pill")
            .align(if (clockAtEnd) Alignment.TopStart else Alignment.TopEnd)
            .padding(
                top = clockTop + drift().y,
                start = if (clockAtEnd) SaverClockSide else 0.dp,
                end = if (clockAtEnd) 0.dp else ChipEnd,
            ),
    )
}

/**
 * The cast chip while Home leaves for a screensaver that carries its picture: from where it sits
 * beside the status pill ([home], its bounds in the window) to the corner it keeps over the
 * screensaver, right or, with the clock there, left, as [SaverCastChip] puts it.
 */
@Composable
fun BoxScope.MovingCastChip(device: CastDevice?, home: Rect?, progress: () -> Float, screenWidth: Dp, now: LocalDateTime) {
    if (device == null) return
    if (home == null) {
        SaverCastChip(device, now)
        return
    }
    val clockAtEnd = AerialSettings.screensaverClock && AerialSettings.clockRight
    val density = LocalDensity.current
    // Where the clock's digits begin: its top padding plus the cap offset, as the clock draws them.
    val clockTop = SaverClockTop + with(density) { SaverClockStyle.fontSize.toDp() } * CAP_TOP
    val drift = saverDrift(now)
    val sidePx = with(density) { SaverClockSide.toPx() }
    val screenPx = with(density) { screenWidth.toPx() }
    val endPx = with(density) { ChipEnd.toPx() }
    val clockTopPx = with(density) { clockTop.toPx() }
    CastChip(
        device = device,
        modifier = Modifier
            .diagLayer("pill")
            .align(Alignment.TopStart)
            .offset {
                val p = progress().coerceIn(0f, 1f)
                val targetLeft = if (clockAtEnd) sidePx else screenPx - endPx - home.width
                val targetTop = clockTopPx + with(density) { drift().y.toPx() }
                IntOffset(
                    (home.left + (targetLeft - home.left) * p).roundToInt(),
                    (home.top + (targetTop - home.top) * p).roundToInt(),
                )
            },
    )
}

/**
 * 小柚投屏's advertisement as the screensaver reads it, for the system dream: there Home, whose
 * view model polls for its chip, is paused behind the dream. Same interval, stops when the dream
 * leaves composition. [initial] is the device Home already showed (SaverHandoff), so the chip is
 * there on the dream's first frame.
 */
@Composable
fun rememberCastDevice(initial: CastDevice? = null): CastDevice? {
    val context = LocalContext.current
    var device by remember { mutableStateOf(initial) }
    LaunchedEffect(Unit) {
        while (isActive) {
            val seen = withContext(Dispatchers.IO) { CastBeacon.probe(context) }
            if (seen != device) {
                device = seen
                DiagLog.i(seen?.let { "cast (screensaver): ${it.name} (${it.ip})" } ?: "cast (screensaver): service not advertising")
            }
            delay(CastBeacon.POLL_MS)
        }
    }
    return device
}
