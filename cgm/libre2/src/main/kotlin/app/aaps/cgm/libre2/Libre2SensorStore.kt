package app.aaps.cgm.libre2

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.Properties

/** What we know about the paired sensor. Byte arrays are kept as they come from the sensor. */
data class Libre2Sensor(
    val uid: ByteArray,
    val info: ByteArray,
    /** 0 = Libre 1, 1 = Libre 2 gen 1, 2 = Libre 2 Plus / gen 2. */
    val generation: Int,
    val serial: String,
    /** Sensor start in algorithm seconds, 0 when not known yet. */
    val start: Long = 0,
    val warmupMinutes: Int = 60,
    val wearMinutes: Int = 14 * 24 * 60,
    /** Bluetooth MAC, null when streaming is not enabled yet. */
    val address: String? = null,
    /** Gen 1: the code used when streaming was enabled. */
    val enableCode: Int = 0,
    /** Gen 1: counts the Bluetooth unlocks, must go up every time. */
    val unlockCount: Int = 0,
    /** Gen 2: streaming provisioning data from the NFC enable command (12 bytes). */
    val provisioning: ByteArray? = null,
    /** Last FRAM sensor state byte: 1 not active, 2 warm-up, 3 ready, 4/5 ended, 6 failure. */
    val sensorState: Int = 0
) {

    val streamingEnabled: Boolean get() = address != null && (generation != 2 || provisioning?.size == 12)

    fun sameSensor(otherUid: ByteArray): Boolean = uid.contentEquals(otherUid)

    override fun equals(other: Any?): Boolean =
        other is Libre2Sensor && uid.contentEquals(other.uid) && info.contentEquals(other.info) && generation == other.generation &&
            serial == other.serial && start == other.start && warmupMinutes == other.warmupMinutes && wearMinutes == other.wearMinutes &&
            address == other.address && enableCode == other.enableCode && unlockCount == other.unlockCount &&
            (provisioning?.contentEquals(other.provisioning) ?: (other.provisioning == null)) && sensorState == other.sensorState

    override fun hashCode(): Int = uid.contentHashCode() * 31 + start.hashCode()
}

/**
 * Saves the sensor and the native algorithm state on this phone only, in private files.
 *
 * Not in `Preferences` on purpose: the uid, the enable code and the provisioning data unlock the
 * sensor, so they must not go into a settings export, and a restored copy on another phone would
 * fight this one for the sensor.
 */
@SingleIn(AppScope::class)
@Inject
class Libre2SensorStore(private val context: Context) {

    // Lazy, so building the DI graph does no disk work (and works in JVM tests).
    private val dir by lazy { File(context.filesDir, "libre2") }
    private val sensorFile by lazy { File(dir, "sensor.properties") }
    private val stateFile by lazy { File(dir, "state.bin") }

    @Synchronized
    fun load(): Libre2Sensor? {
        if (!sensorFile.exists()) return null
        val p = Properties()
        runCatching { sensorFile.inputStream().use { p.load(it) } }.onFailure { return null }
        val uid = p.getProperty(UID)?.decode() ?: return null
        val info = p.getProperty(INFO)?.decode() ?: return null
        return Libre2Sensor(
            uid = uid,
            info = info,
            generation = p.int(GENERATION, -1),
            serial = p.getProperty(SERIAL, ""),
            start = p.getProperty(START)?.toLongOrNull() ?: 0,
            warmupMinutes = p.int(WARMUP, 60),
            wearMinutes = p.int(WEAR, 14 * 24 * 60),
            address = p.getProperty(ADDRESS),
            enableCode = p.int(ENABLE_CODE, 0),
            unlockCount = p.int(UNLOCK_COUNT, 0),
            provisioning = p.getProperty(PROVISIONING)?.decode(),
            sensorState = p.int(SENSOR_STATE, 0)
        )
    }

    @Synchronized
    fun save(sensor: Libre2Sensor) {
        val p = Properties()
        p.setProperty(UID, sensor.uid.encode())
        p.setProperty(INFO, sensor.info.encode())
        p.setProperty(GENERATION, sensor.generation.toString())
        p.setProperty(SERIAL, sensor.serial)
        p.setProperty(START, sensor.start.toString())
        p.setProperty(WARMUP, sensor.warmupMinutes.toString())
        p.setProperty(WEAR, sensor.wearMinutes.toString())
        sensor.address?.let { p.setProperty(ADDRESS, it) }
        p.setProperty(ENABLE_CODE, sensor.enableCode.toString())
        p.setProperty(UNLOCK_COUNT, sensor.unlockCount.toString())
        sensor.provisioning?.let { p.setProperty(PROVISIONING, it.encode()) }
        p.setProperty(SENSOR_STATE, sensor.sensorState.toString())
        val bytes = ByteArrayOutputStream().also { p.store(it, null) }.toByteArray()
        writeSafely(sensorFile, bytes)
    }

    @Synchronized
    fun loadState(): ByteArray? = if (stateFile.exists()) stateFile.readBytes() else null

    @Synchronized
    fun saveState(state: ByteArray) = writeSafely(stateFile, state)

    @Synchronized
    fun clear() {
        sensorFile.delete()
        stateFile.delete()
    }

    /** Writes to a temporary file first, so a crash never leaves half a file. */
    private fun writeSafely(target: File, bytes: ByteArray) {
        dir.mkdirs()
        val temp = File(dir, target.name + ".tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) {
            target.writeBytes(bytes)
            temp.delete()
        }
    }

    private fun Properties.int(key: String, default: Int): Int = getProperty(key)?.toIntOrNull() ?: default
    private fun ByteArray.encode(): String = Base64.getEncoder().encodeToString(this)
    private fun String.decode(): ByteArray? = runCatching { Base64.getDecoder().decode(this) }.getOrNull()

    private companion object {

        const val UID = "uid"
        const val INFO = "info"
        const val GENERATION = "generation"
        const val SERIAL = "serial"
        const val START = "start"
        const val WARMUP = "warmup"
        const val WEAR = "wear"
        const val ADDRESS = "address"
        const val ENABLE_CODE = "enable_code"
        const val UNLOCK_COUNT = "unlock_count"
        const val PROVISIONING = "provisioning"
        const val SENSOR_STATE = "sensor_state"
    }
}
