package app.aaps.cgm.libre2

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.units.BloodGlucose
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.logging.LTag
import app.aaps.core.keys.BooleanKey
import app.aaps.core.keys.interfaces.Preferences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId

/**
 * Writes glucose values to Google Health Connect. Does nothing when Health Connect is missing
 * or export is off. Each value has a fixed record id, so writing the same value
 * again replaces it and never makes a copy.
 */
@SingleIn(AppScope::class)
@Inject
class Libre2HealthConnect(
    private val context: Context,
    private val aapsLogger: AAPSLogger,
    private val preferences: Preferences
) {

    private val device = Device(type = Device.TYPE_UNKNOWN, manufacturer = "Abbott", model = "FreeStyle Libre 2")

    fun isAvailable(): Boolean = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    suspend fun isGranted(): Boolean = try {
        isAvailable() && HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions().contains(WRITE_PERMISSION)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        aapsLogger.error(LTag.BGSOURCE, "Libre2: checking Health Connect permission failed", e)
        false
    }

    suspend fun write(readings: List<Libre2Reading>) {
        if (readings.isEmpty() || !preferences.get(BooleanKey.BgSourceExportToHealthConnect) || !isGranted()) return
        try {
            val zone = ZoneId.systemDefault()
            val records = readings.map {
                val time = Instant.ofEpochMilli(it.timestamp)
                BloodGlucoseRecord(
                    time = time,
                    zoneOffset = zone.rules.getOffset(time),
                    level = BloodGlucose.milligramsPerDeciliter(it.mgdl.toDouble()),
                    specimenSource = BloodGlucoseRecord.SPECIMEN_SOURCE_INTERSTITIAL_FLUID,
                    mealType = 0,
                    relationToMeal = BloodGlucoseRecord.RELATION_TO_MEAL_UNKNOWN,
                    metadata = Metadata.autoRecorded(device, clientRecordId = "libre2-${it.timestamp}")
                )
            }
            HealthConnectClient.getOrCreate(context).insertRecords(records)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            aapsLogger.error(LTag.BGSOURCE, "Libre2: Health Connect export failed", e)
        }
    }

    companion object {

        val WRITE_PERMISSION: String = HealthPermission.getWritePermission(BloodGlucoseRecord::class)
    }
}
