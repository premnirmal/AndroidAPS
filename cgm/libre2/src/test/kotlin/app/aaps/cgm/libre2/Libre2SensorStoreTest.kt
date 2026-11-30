package app.aaps.cgm.libre2

import android.content.Context
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.io.File

class Libre2SensorStoreTest {

    @TempDir lateinit var dir: File

    private fun store() = Libre2SensorStore(mock<Context> { on { filesDir } doReturn dir })

    @Test
    fun sensorSurvivesSaveAndLoad() {
        val sensor = Libre2Sensor(
            uid = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8),
            info = byteArrayOf(9, 8, 7, 6, 5, 4),
            generation = 2,
            serial = "3QKE7HNJM28",
            start = 500_000_000L,
            address = "FF:0B:0A:03:02:01",
            enableCode = 42,
            unlockCount = 3,
            provisioning = ByteArray(12) { it.toByte() },
            sensorState = 3
        )
        store().save(sensor)

        assertThat(store().load()).isEqualTo(sensor)
    }

    @Test
    fun clearRemovesSensorAndState() {
        val store = store()
        store.save(Libre2Sensor(uid = ByteArray(8), info = ByteArray(6), generation = 1, serial = "X"))
        store.saveState(byteArrayOf(1, 2, 3))
        assertThat(store.loadState()).isEqualTo(byteArrayOf(1, 2, 3))

        store.clear()

        assertThat(store.load()).isNull()
        assertThat(store.loadState()).isNull()
    }
}
