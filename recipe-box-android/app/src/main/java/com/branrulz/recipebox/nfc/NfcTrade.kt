package com.branrulz.recipebox.nfc

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.cardemulation.CardEmulation
import android.nfc.cardemulation.HostApduService
import android.nfc.tech.IsoDep
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.branrulz.recipebox.data.Recipe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether this phone can trade by tapping. */
enum class NfcStatus { READY, OFF, NO_NFC, NO_CARD_EMULATION }

sealed interface SendState {
    data object Idle : SendState
    data object Waiting : SendState
    data class Sending(val sent: Int, val total: Int) : SendState
    data object Sent : SendState
    data class Failed(val message: String) : SendState
}

sealed interface ReceiveState {
    data object Idle : ReceiveState
    data object Waiting : ReceiveState
    /** Listening quietly in the background (Import tab open); nothing on screen yet. */
    data object Listening : ReceiveState
    data class Receiving(val received: Int, val total: Int) : ReceiveState
    class Got(val recipe: Recipe, val photo: ByteArray?) : ReceiveState
    /** Something went wrong; the phone keeps listening so they can just tap again. */
    data class Retry(val message: String) : ReceiveState
}

/**
 * Tap-to-trade, shared by the screen and the background NFC service.
 *
 * Sending: the phone pretends to be a contactless card ("host card emulation",
 * the same feature tap-to-pay uses) and hands the recipe to whoever reads it.
 * Receiving: the phone acts as a card reader, like a payment terminal.
 */
object NfcTrade {

    private val _send = MutableStateFlow<SendState>(SendState.Idle)
    val sendState: StateFlow<SendState> = _send.asStateFlow()

    private val _receive = MutableStateFlow<ReceiveState>(ReceiveState.Idle)
    val receiveState: StateFlow<ReceiveState> = _receive.asStateFlow()

    /** What the card-emulation service hands out. Null when not sending. */
    @Volatile
    internal var sender: TradeProtocol.Sender? = null
        private set

    fun status(context: Context): NfcStatus {
        val adapter = NfcAdapter.getDefaultAdapter(context) ?: return NfcStatus.NO_NFC
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)) return NfcStatus.NO_CARD_EMULATION
        return if (adapter.isEnabled) NfcStatus.READY else NfcStatus.OFF
    }

    // ---------- Sending ----------

    fun startSending(activity: Activity, recipe: Recipe, senderName: String, photo: ByteArray? = null) {
        // The photo rides along if it fits; otherwise the card goes without it.
        val withPhoto = photo?.let { TradeCodec.encode(recipe, senderName, it) }
        val payload = withPhoto?.takeIf { it.size <= TradeProtocol.MAX_PAYLOAD } ?: TradeCodec.encode(recipe, senderName)
        if (payload.size > TradeProtocol.MAX_PAYLOAD) {
            _send.value = SendState.Failed("This recipe is too long to send by tapping. Use Export card instead.")
            return
        }
        sender = TradeProtocol.Sender(
            payload,
            onProgress = { sent, total -> if (_send.value !is SendState.Sent) _send.value = SendState.Sending(sent, total) },
            onDone = {
                _send.value = SendState.Sent
                vibrate(activity.applicationContext, success = true)
            },
        )
        _send.value = SendState.Waiting
        preferOurService(activity, true)
    }

    fun stopSending(activity: Activity) {
        sender = null
        _send.value = SendState.Idle
        preferOurService(activity, false)
    }

    /** Call from onResume/onPause: Android only honours the preference while the screen is in front. */
    fun onResume(activity: Activity) {
        if (sender != null) preferOurService(activity, true)
        if (_receive.value != ReceiveState.Idle) enableReader(activity)
    }

    fun onPause(activity: Activity) {
        if (sender != null) preferOurService(activity, false)
        if (_receive.value != ReceiveState.Idle) NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
    }

    private fun preferOurService(activity: Activity, on: Boolean) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        runCatching {
            val ce = CardEmulation.getInstance(adapter)
            if (on) ce.setPreferredService(activity, ComponentName(activity, RecipeCardService::class.java))
            else ce.unsetPreferredService(activity)
        }
    }

    // ---------- Receiving ----------

    fun startReceiving(activity: Activity) {
        _receive.value = ReceiveState.Waiting
        enableReader(activity)
    }

    /**
     * Listen without a Receive screen: used while the Import tab is open. Stray
     * taps (a bank card, a phone brushing past) are ignored; a real trade shows
     * up as [ReceiveState.Receiving] and then [ReceiveState.Got].
     */
    fun listen(activity: Activity) {
        if (_receive.value != ReceiveState.Idle) return
        _receive.value = ReceiveState.Listening
        enableReader(activity)
    }

    /** Stop background listening (does nothing if a trade is under way or the Receive screen is open). */
    fun stopListening(activity: Activity) {
        if (_receive.value != ReceiveState.Listening) return
        _receive.value = ReceiveState.Idle
        NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
    }

    fun stopReceiving(activity: Activity) {
        _receive.value = ReceiveState.Idle
        NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
    }

    /** After a recipe arrives, stop reading so the same tap isn't picked up twice. */
    private fun pauseReader(activity: Activity) {
        NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
    }

    private fun enableReader(activity: Activity) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        val extras = Bundle().apply { putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 250) }
        adapter.enableReaderMode(activity, { tag -> onTag(activity, tag) }, flags, extras)
    }

    /** Runs on a background thread whenever a phone or card comes into range. */
    private fun onTag(activity: Activity, tag: Tag) {
        if (_receive.value is ReceiveState.Got || _receive.value == ReceiveState.Idle) return
        // Listening in the background: only speak up once a real trade has started.
        val quiet = _receive.value == ReceiveState.Listening
        var started = false
        val iso = IsoDep.get(tag)
        if (iso == null) {
            if (!quiet) _receive.value = ReceiveState.Retry("That's not a phone. Touch the back of the sender's phone.")
            return
        }
        try {
            iso.connect()
            iso.timeout = 3000
            val bytes = TradeProtocol.receive(
                transceive = { iso.transceive(it) },
                onProgress = { got, total -> started = true; _receive.value = ReceiveState.Receiving(got, total) },
            )
            val got = TradeCodec.decodeWithPhoto(bytes)
            _receive.value = ReceiveState.Got(got.recipe, got.photo)
            vibrate(activity.applicationContext, success = true)
            activity.runOnUiThread { pauseReader(activity) }
        } catch (e: TradeProtocol.TradeException) {
            if (quiet && e.notOurs) return
            _receive.value = ReceiveState.Retry(e.message ?: "Something went wrong. Try again.")
            vibrate(activity.applicationContext, success = false)
        } catch (e: Exception) {
            // Usually the phones moved apart mid-transfer (TagLostException / IOException).
            if (quiet && !started) return
            _receive.value = ReceiveState.Retry("The phones moved apart. Hold them together a little longer.")
            vibrate(activity.applicationContext, success = false)
        } finally {
            runCatching { iso.close() }
        }
    }

    /** Ready to listen again after a recipe was accepted or declined. */
    fun receiveAnother(activity: Activity) = startReceiving(activity)

    private fun vibrate(context: Context, success: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val effect = if (success) VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE)
        else VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60), -1)
        runCatching { vibrator?.vibrate(effect) }
    }
}

/**
 * Answers NFC readers on Android's behalf. Android starts it automatically when
 * another phone in Receive mode asks for our app ID, much like a payment app.
 */
class RecipeCardService : HostApduService() {
    override fun processCommandApdu(commandApdu: ByteArray, extras: Bundle?): ByteArray {
        val sender = NfcTrade.sender ?: return TradeProtocol.SW_NOT_READY
        return sender.process(commandApdu)
    }

    override fun onDeactivated(reason: Int) = Unit
}
