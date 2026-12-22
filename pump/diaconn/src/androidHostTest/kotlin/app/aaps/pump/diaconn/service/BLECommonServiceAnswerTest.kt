package app.aaps.pump.diaconn.service

import app.aaps.core.interfaces.di.MetroMemberInjector
import app.aaps.core.interfaces.pump.ble.Advertisement
import app.aaps.core.interfaces.pump.ble.BleResult
import app.aaps.core.interfaces.pump.ble.CharacteristicId
import app.aaps.core.interfaces.pump.ble.CharacteristicProperty
import app.aaps.core.interfaces.pump.ble.DeviceId
import app.aaps.core.interfaces.pump.ble.EmulatedBleCentral
import app.aaps.core.interfaces.pump.ble.EmulatedPeripheral
import app.aaps.core.interfaces.pump.ble.GattServices
import app.aaps.core.interfaces.pump.ble.PeripheralLink
import app.aaps.core.interfaces.pump.ble.WriteType
import app.aaps.pump.diaconn.DiaconnG8Pump
import app.aaps.pump.diaconn.packet.AppConfirmSettingPacket
import app.aaps.pump.diaconn.packet.AppConfirmSettingResponsePacket
import app.aaps.pump.diaconn.packet.DiaconnG8Packet
import app.aaps.pump.diaconn.packet.DiaconnG8ResponseMessageHashTable
import app.aaps.pump.diaconn.packet.DiaconnG8SettingResponseMessageHashTable
import app.aaps.pump.diaconn.packet.TempBasalSettingPacket
import app.aaps.shared.tests.TestBaseWithProfile
import app.aaps.shared.tests.generatedTextResolver
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Which request an answer of the pump wakes. The pump here is a script: the test sees each request as it was written,
 * and sends each answer itself.
 */
class BLECommonServiceAnswerTest : TestBaseWithProfile() {

    private lateinit var diaconnG8Pump: DiaconnG8Pump
    private lateinit var service: BLECommonService
    private lateinit var settingAnswers: DiaconnG8SettingResponseMessageHashTable

    private val pump = ScriptedPump()
    private val central = EmulatedBleCentral().also { it.add(pump, bonded = true) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val packetInjector = MetroMemberInjector {
        if (it is DiaconnG8Packet) {
            it.aapsLogger = aapsLogger
            it.dateUtil = dateUtil
        }
        when (it) {
            is TempBasalSettingPacket          -> it.diaconnG8Pump = diaconnG8Pump
            is AppConfirmSettingPacket         -> it.diaconnG8Pump = diaconnG8Pump
            is AppConfirmSettingResponsePacket -> it.diaconnG8Pump = diaconnG8Pump
        }
        true
    }

    @BeforeEach
    fun connect() {
        diaconnG8Pump = DiaconnG8Pump(aapsLogger, dateUtil, decimalFormatter)
        settingAnswers = DiaconnG8SettingResponseMessageHashTable(packetInjector)
        service = BLECommonService(
            packetInjector, aapsLogger, generatedTextResolver(), rxBus, DiaconnG8ResponseMessageHashTable(packetInjector), settingAnswers,
            diaconnG8Pump, mock(), central, appScope
        )
        assertThat(service.connect("test", ADDRESS)).isTrue()
        awaitTrue("the link is up") { service.isConnected }
    }

    @AfterEach
    fun disconnect() {
        if (::service.isInitialized) service.disconnect("test")
        appScope.cancel()
    }

    /**
     * The answer to a setting brings the confirmation code, and the driver sends the confirm as soon as it sees the code.
     * When the answer was still being handled then, it counted as the answer to the confirm too: the temp basal was
     * reported as not set, while the pump took the confirm and started it (DiaconnScenarioTest on CircleCI, 2026-12-15).
     */
    @Test
    fun anAnswerStillBeingHandledDoesNotWakeTheNextRequest() {
        val codeIsRead = CountDownLatch(1)
        val confirmIsSent = CountDownLatch(1)
        settingAnswers.put(object : DiaconnG8Packet(packetInjector) {
            init {
                msgType = TEMP_BASAL_ANSWER
            }

            override fun handleMessage(data: ByteArray) {
                codeIsRead.countDown()
                check(confirmIsSent.await(5, TimeUnit.SECONDS)) { "The confirm was not sent" }
            }
        })
        val setting = TempBasalSettingPacket(packetInjector, 1, 2, 1100)
        val confirm = AppConfirmSettingPacket(packetInjector, setting.msgType, 138314)

        service.sendMessage(setting, NO_WAIT)
        pump.answer(pump.awaitWritten(1).last(), TEMP_BASAL_ANSWER)
        assertThat(codeIsRead.await(5, TimeUnit.SECONDS)).isTrue()
        service.sendMessage(confirm, NO_WAIT)
        confirmIsSent.countDown()
        awaitTrue("the setting is answered") { setting.isReceived }

        assertThat(confirm.isReceived).isFalse()

        pump.answer(pump.awaitWritten(2).last(), CONFIRM_ANSWER)
        awaitTrue("the confirm is answered") { confirm.isReceived }

        assertThat(diaconnG8Pump.confirmResult).isEqualTo(0)
    }

    /** An answer that comes after the next request was sent belongs to the old request. */
    @Test
    fun aLateAnswerDoesNotWakeTheNextRequest() {
        val first = AppConfirmSettingPacket(packetInjector, 0x0A, 138314)
        val second = AppConfirmSettingPacket(packetInjector, 0x0A, 428171)
        service.sendMessage(first, NO_WAIT)
        service.sendMessage(second, NO_WAIT)

        pump.answer(pump.awaitWritten(2).first(), CONFIRM_ANSWER)
        awaitTrue("the first request is answered") { first.isReceived }

        assertThat(second.isReceived).isFalse()
    }

    private fun awaitTrue(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out: $what" }
            Thread.sleep(20)
        }
    }

    /** A pump that answers nothing by itself. */
    private inner class ScriptedPump : EmulatedPeripheral {

        override val device: DeviceId = DeviceId(ADDRESS)

        override val services: GattServices = GattServices(
            mapOf(
                DiaconnGatt.NOTIFY to setOf(CharacteristicProperty.NOTIFY),
                DiaconnGatt.WRITE to setOf(CharacteristicProperty.WRITE_WITHOUT_RESPONSE)
            )
        )

        /** The requests as they came to the pump. */
        private val written = CopyOnWriteArrayList<ByteArray>()

        @Volatile private var link: PeripheralLink? = null

        override fun advertisement(): Advertisement? = null

        override suspend fun onConnect(link: PeripheralLink): Boolean {
            this.link = link
            return true
        }

        override suspend fun onWrite(link: PeripheralLink, characteristic: CharacteristicId, data: ByteArray, type: WriteType): BleResult<Unit> {
            written.add(data)
            return BleResult.Ok(Unit)
        }

        /** The requests, once [count] of them came. */
        fun awaitWritten(count: Int): List<ByteArray> {
            awaitTrue("$count requests are written") { written.size >= count }
            return written.toList()
        }

        /** Sends the pump's answer [type] to [request], with its number and the result 0. */
        fun answer(request: ByteArray, type: Byte) {
            val packet = DiaconnG8Packet(packetInjector)
            val buffer = packet.prefixEncode(type, packet.getSeq(request), DiaconnG8Packet.MSG_CON_END)
            buffer.put(0)
            assertThat(link?.send(DiaconnGatt.NOTIFY, packet.suffixEncode(buffer))).isTrue()
        }
    }

    private companion object {

        const val ADDRESS = "00:00:00:00:00:01"
        const val TEMP_BASAL_ANSWER = 0x8A.toByte()
        const val CONFIRM_ANSWER = 0xB7.toByte()

        /** A request that goes on at once, as one whose wait has ended. */
        const val NO_WAIT = 1L
    }
}
