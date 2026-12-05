package com.branrulz.recipebox.nfc

import java.util.zip.CRC32

/**
 * The conversation two phones have when they touch, using the same NFC
 * command format (ISO 7816-4 "APDUs") that contactless payment cards use.
 *
 *   Receiver (acts like a card reader)        Sender (acts like a contactless card)
 *   ─────────────────────────────────         ─────────────────────────────────────
 *   SELECT our app ID                    →
 *                                        ←    version, total size, checksum
 *   READ piece 0, 1, 2 …                 →
 *                                        ←    up to 240 bytes of the recipe each
 *   DONE                                 →    (sender shows "Sent!")
 *
 * This file is plain Kotlin with no Android code, so the whole exchange can be
 * unit-tested on a computer by wiring a [Sender] straight to [receive].
 */
object TradeProtocol {

    /** Our app ID. IDs starting with F are reserved for private use like this. ("F0" + "RECIPE") */
    val AID: ByteArray = hex("F0524543495045")

    const val VERSION: Byte = 1
    const val CHUNK_SIZE = 240
    const val MAX_PAYLOAD = 60_000

    private const val CLA_PROPRIETARY: Byte = 0x80.toByte()
    private const val INS_READ: Byte = 0xB0.toByte()
    private const val INS_DONE: Byte = 0xD0.toByte()

    val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
    /** "Not found": this phone isn't sending a recipe right now. */
    val SW_NOT_READY = byteArrayOf(0x6A.toByte(), 0x82.toByte())
    val SW_WRONG_PARAMS = byteArrayOf(0x6B.toByte(), 0x00)
    val SW_UNKNOWN_COMMAND = byteArrayOf(0x6D.toByte(), 0x00)

    fun selectCommand(): ByteArray =
        byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, AID.size.toByte()) + AID + byteArrayOf(0x00)

    fun readCommand(index: Int): ByteArray =
        byteArrayOf(CLA_PROPRIETARY, INS_READ, (index shr 8).toByte(), index.toByte(), 0x00)

    fun doneCommand(): ByteArray = byteArrayOf(CLA_PROPRIETARY, INS_DONE, 0x00, 0x00)

    fun isSelectForUs(apdu: ByteArray): Boolean {
        if (apdu.size < 5 + AID.size) return false
        if (apdu[0] != 0x00.toByte() || apdu[1] != 0xA4.toByte() || apdu[2] != 0x04.toByte()) return false
        val len = apdu[4].toInt() and 0xFF
        return len == AID.size && apdu.copyOfRange(5, 5 + len).contentEquals(AID)
    }

    /** The sending phone's side. Answers each command the receiver sends. */
    class Sender(
        private val payload: ByteArray,
        private val onProgress: (sentBytes: Int, totalBytes: Int) -> Unit = { _, _ -> },
        private val onDone: () -> Unit = {},
    ) {
        init {
            require(payload.isNotEmpty() && payload.size <= MAX_PAYLOAD) { "Recipe is too large to send." }
        }

        private val crc = CRC32().apply { update(payload) }.value
        private val chunks = (payload.size + CHUNK_SIZE - 1) / CHUNK_SIZE

        fun process(apdu: ByteArray): ByteArray {
            if (isSelectForUs(apdu)) {
                onProgress(0, payload.size)
                return byteArrayOf(VERSION) + int32(payload.size) + int32(crc.toInt()) + SW_OK
            }
            if (apdu.size < 4 || apdu[0] != CLA_PROPRIETARY) return SW_UNKNOWN_COMMAND
            return when (apdu[1]) {
                INS_READ -> {
                    val index = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
                    if (index >= chunks) return SW_WRONG_PARAMS
                    val start = index * CHUNK_SIZE
                    val end = minOf(start + CHUNK_SIZE, payload.size)
                    onProgress(end, payload.size)
                    payload.copyOfRange(start, end) + SW_OK
                }
                INS_DONE -> {
                    onDone()
                    SW_OK
                }
                else -> SW_UNKNOWN_COMMAND
            }
        }
    }

    /** [notOurs]: the other side isn't Recipe Box at all (a bank card, a transit pass…). */
    class TradeException(message: String, val notOurs: Boolean = false) : Exception(message)

    /**
     * The receiving phone's side. [transceive] sends one command to the other
     * phone and returns its answer. Returns the recipe bytes, already checked.
     */
    fun receive(
        transceive: (ByteArray) -> ByteArray,
        onProgress: (receivedBytes: Int, totalBytes: Int) -> Unit = { _, _ -> },
    ): ByteArray {
        val header = transceive(selectCommand())
        if (!header.endsWith(SW_OK)) {
            throw TradeException(
                if (header.endsWith(SW_NOT_READY)) "The other phone isn't sending yet. Ask them to tap 📤 Send."
                else "That isn't a phone sending a recipe.",
                notOurs = !header.endsWith(SW_NOT_READY),
            )
        }
        if (header.size != 1 + 4 + 4 + 2) throw TradeException("The other phone sent something unexpected.")
        if (header[0] != VERSION) throw TradeException("The other phone has a different version of Recipe Box. Update both apps.")
        val total = readInt32(header, 1)
        val expectedCrc = readInt32(header, 5)
        if (total <= 0 || total > MAX_PAYLOAD) throw TradeException("The other phone sent something unexpected.")

        val out = java.io.ByteArrayOutputStream(total)
        var index = 0
        while (out.size() < total) {
            val resp = transceive(readCommand(index))
            if (!resp.endsWith(SW_OK) || resp.size <= 2) throw TradeException("The transfer was interrupted. Hold the phones together and try again.")
            out.write(resp, 0, resp.size - 2)
            onProgress(minOf(out.size(), total), total)
            index++
        }
        val data = out.toByteArray()
        if (data.size != total) throw TradeException("The transfer was garbled. Try again.")
        val crc = CRC32().apply { update(data) }.value.toInt()
        if (crc != expectedCrc) throw TradeException("The transfer was garbled. Try again.")

        // Let the sender know it worked. If this last message is lost, we still have the recipe.
        runCatching { transceive(doneCommand()) }
        return data
    }

    private fun ByteArray.endsWith(sw: ByteArray) =
        size >= 2 && this[size - 2] == sw[0] && this[size - 1] == sw[1]

    private fun int32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    private fun readInt32(b: ByteArray, at: Int) =
        ((b[at].toInt() and 0xFF) shl 24) or ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or (b[at + 3].toInt() and 0xFF)

    fun hex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
