package app.aaps.ui.compose.main

import app.aaps.core.interfaces.bgQualityCheck.BgQualityCheck
import app.aaps.core.interfaces.source.CgmAttention

/**
 * Whether the bottom bar shows the BG source button, which opens the source's own screen: the BG looks flat or doubled,
 * or a CGM driver needs the user ([attention], always null on a client: the master's driver is not its own).
 */
fun showBgSourceShortcut(quality: BgQualityCheck.State, attention: CgmAttention?, hasScreen: Boolean): Boolean =
    hasScreen && (quality == BgQualityCheck.State.FLAT || quality == BgQualityCheck.State.DOUBLED || attention != null)
