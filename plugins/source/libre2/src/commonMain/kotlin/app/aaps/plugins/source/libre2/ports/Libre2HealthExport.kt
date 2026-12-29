package app.aaps.plugins.source.libre2.ports

import app.aaps.core.keys.interfaces.TextRef
import app.aaps.plugins.source.libre2.Libre2Reading

/** Copies the stored values to the health app of the phone (Google Health Connect), when the user turned that on. */
interface Libre2HealthExport {

    /** Writes [readings], or does nothing when the export is off or not allowed. Never throws for a failed write. */
    suspend fun write(readings: List<Libre2Reading>)

    /** The user turns the export on: asks for the permission. Gives the reason when the phone cannot do it, else null. */
    fun requestPermission(): TextRef?
}
