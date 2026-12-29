package app.aaps.ui.compose.overview.chips

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.aaps.core.data.model.RM
import app.aaps.core.ui.CoreUiStrings
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.core.ui.compose.AapsTheme
import app.aaps.core.ui.compose.LocalAapsScale
import app.aaps.core.ui.compose.icons.IcQuestion
import app.aaps.core.ui.compose.stringResource
import app.aaps.core.interfaces.overview.SmbState
import app.aaps.ui.compose.overview.graphs.TriangleShape

/**
 * The running mode chip of the Trio info sheet. The AAPS overview shows the running mode in its pill and
 * around BG instead, see `OverviewPill` and `RunningModeRing`.
 */
/**
 * [mode] is null when no running mode is known for now - a client that has never synced a permanent
 * record, or a database that has just been reset. That is drawn as a question mark rather than as
 * [RM.Mode.DISABLED_LOOP], which would tell the user the loop is off when nothing of the sort is
 * known.
 */
@Composable
fun RunningModeChip(
    mode: RM.Mode?,
    text: String,
    modifier: Modifier = Modifier,
    remaining: String = "",
    sceneManaged: Boolean = false,
    smbState: SmbState = SmbState.OFF,
    enabled: Boolean = true,
    onClick: () -> Unit = {}
) {
    val iconColor = mode?.toColor() ?: MaterialTheme.colorScheme.onSurfaceVariant
    // A suspended or disconnected pump is a problem and gets a fill. Another temporary mode (super
    // bolus) only its icon
    val isProblem = mode?.isProblem() == true
    val containerColor = if (isProblem) iconColor.copy(alpha = CHIP_PROBLEM_FILL_ALPHA) else Color.Transparent

    val haptic = LocalHapticFeedback.current

    // Disable the clickable Surface's 48dp minimum interactive size so this content-width chip
    // isn't padded to 48dp and centered, which would inset it ~6dp from the column's left edge
    // (same guard IobChip uses).
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Surface(
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
            enabled = enabled,
            shape = RoundedCornerShape(AapsSpacing.chipCornerRadius),
            color = containerColor,
            modifier = modifier
                .height(AapsSpacing.chipHeight * LocalAapsScale.current)
        ) {
            Box(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .fillMaxHeight()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = AapsSpacing.medium, end = AapsSpacing.small, top = AapsSpacing.small, bottom = AapsSpacing.small)
                ) {
                    Box(modifier = Modifier.size(AapsSpacing.chipIconSize)) {
                        Icon(
                            imageVector = mode?.toIcon() ?: IcQuestion,
                            contentDescription = text,
                            tint = iconColor,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (smbState != SmbState.OFF) {
                            // Only a small drawn triangle; named so the chip reads "Closed Loop, SMB".
                            // Filled when SMB runs, only an outline when a constraint stops it now.
                            val smbLabel = stringResource(CoreUiStrings.smb_shortname)
                            val smbColor = AapsTheme.elementColors.insulin
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 4.dp, y = 4.dp)
                                    .size(13.dp)
                                    .then(
                                        if (smbState == SmbState.ON) Modifier.background(smbColor, TriangleShape)
                                        else Modifier.border(1.5.dp, smbColor, TriangleShape)
                                    )
                                    .semantics { contentDescription = smbLabel }
                            )
                        }
                    }
                    if (remaining.isNotEmpty()) {
                        Text(
                            text = remaining,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = AapsSpacing.small)
                        )
                    }
                    if (sceneManaged) {
                        SceneBadge(modifier = Modifier.padding(start = AapsSpacing.small))
                    }
                }
            }
        }
    }
}
