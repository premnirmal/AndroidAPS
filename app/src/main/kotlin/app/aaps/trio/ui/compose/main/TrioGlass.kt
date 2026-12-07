package app.aaps.trio.ui.compose.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

/** Blur radius for the content seen through the glass. Strong enough that text behind it can not be read. */
private val GlassBlurRadius = 40.dp

/** How much surface color is laid over the blurred content, so icons stay easy to read. */
private const val GlassTintAlpha = 0.55f

/** Alpha of the thin outline around each glass shape. */
private const val GlassBorderAlpha = 0.3f

/** Rounded "pill" shape of the floating bar. */
internal val GlassBarShape = RoundedCornerShape(28.dp)

/**
 * The screen content that the glass bottom bar shows (blurred) behind itself.
 *
 * Create it with [rememberGlassBackdrop], put [glassBackdropSource] on the content, and give the
 * same object to the bar. The content is drawn into [layer] every frame. [origin] is where the
 * content sits on the screen, so a glass shape can line up its blurred copy with the real content.
 */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {

    internal var origin by mutableStateOf(Offset.Unspecified)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Records this content into [backdrop], so the glass bottom bar can show it blurred. */
fun Modifier.glassBackdropSource(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * A "liquid glass" shape: it shows a blurred copy of the content behind it, with a thin surface
 * tint and outline on top. Only the copy is blurred. [content] stays sharp.
 */
@Composable
internal fun GlassSurface(
    backdrop: GlassBackdrop,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    // Where this shape sits on the screen. Unspecified until the first layout, so we never draw
    // the blurred copy in the wrong place on the first frame.
    var position by remember { mutableStateOf(Offset.Unspecified) }
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = GlassBorderAlpha)
    val tintColor = MaterialTheme.colorScheme.surface.copy(alpha = GlassTintAlpha)
    // The screen background color (the Scaffold default). See the first layer below.
    val backgroundColor = MaterialTheme.colorScheme.background
    // No elevation shadow here: Android draws the inside of a shadow as a flat shape under the
    // view. An opaque view hides it, but the glass is see-through, so it showed as a line under
    // the bar and a polygon under the round button. The outline and the blur set the glass apart.
    Box(
        modifier = modifier
            .clip(shape)
            .border(1.dp, borderColor, shape)
            .onGloballyPositioned { position = it.positionInRoot() }
    ) {
        // An opaque layer in the screen background color. The real content is also drawn under
        // the glass, and the blurred copy is see-through where the content has no background of
        // its own. Without this layer the sharp content showed through the blur and could be read.
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .background(backgroundColor)
        )
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    renderEffect = BlurEffect(
                        radiusX = GlassBlurRadius.toPx(),
                        radiusY = GlassBlurRadius.toPx(),
                        edgeTreatment = TileMode.Decal
                    )
                    clip = true
                }
                .drawBehind {
                    val origin = backdrop.origin
                    if (position.isSpecified && origin.isSpecified) {
                        translate(left = origin.x - position.x, top = origin.y - position.y) {
                            drawLayer(backdrop.layer)
                        }
                    }
                }
        )
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .background(tintColor)
        )
        content()
    }
}
