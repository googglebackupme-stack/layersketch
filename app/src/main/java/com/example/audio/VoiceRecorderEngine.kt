package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Fully offline 16-bit mono PCM WAV voice recorder & audio ducking math utilities.
 * Zero network, zero speech recognition, zero AI voice.
 */
class VoiceRecorderEngine(
    private val sampleRate: Int = DEFAULT_SAMPLE_RATE
) {
    @Volatile
    private var isRecording = false

    @Volatile
    private var recorderThread: Thread? = null

    @Volatile
    private var currentOutputFile: File? = null

    @Volatile
    private var startWallMs: Long = 0L

    @Volatile
    private var latestAmplitude: Float = 0f

    fun getLatestAmplitude(): Float = latestAmplitude

    fun isActive(): Boolean = isRecording

    fun getElapsedMs(): Long =
        if (isRecording) (System.currentTimeMillis() - startWallMs).coerceAtLeast(0L) else 0L

    /**
     * Begins recording mono 16-bit PCM WAV into [outputFile]. Caller MUST ensure
     * `Manifest.permission.RECORD_AUDIO` has already been granted.
     * Returns true if recording started successfully, false otherwise (never crashes).
     */
    @SuppressLint("MissingPermission")
    fun startRecording(outputFile: File, onError: ((String) -> Unit)? = null): Boolean {
        if (isRecording) stopRecording()
        return try {
            outputFile.parentFile?.mkdirs()
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                onError?.invoke("মাইক্রোফোন বাফার চালু করা যায়নি")
                return false
            }
            val bufSize = (minBuf * 2).coerceAtLeast(sampleRate / 5)
            val audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize
            )
            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                try { audioRecord.release() } catch (_: Exception) {}
                onError?.invoke("মাইক্রোফোন চালু করা যায়নি")
                return false
            }

            currentOutputFile = outputFile
            isRecording = true
            startWallMs = System.currentTimeMillis()
            audioRecord.startRecording()

            recorderThread = thread(name = "AkibukiVoiceRec", isDaemon = true) {
                var totalDataBytes = 0L
                val shortBuf = ShortArray(bufSize / 2)
                val byteBuf = ByteArray(shortBuf.size * 2)
                var fos: FileOutputStream? = null
                try {
                    fos = FileOutputStream(outputFile)
                    // Write placeholder 44-byte WAV header
                    fos.write(ByteArray(44))
                    while (isRecording) {
                        val readShorts = audioRecord.read(shortBuf, 0, shortBuf.size)
                        if (readShorts > 0) {
                            var peak = 0
                            for (i in 0 until readShorts) {
                                val s = shortBuf[i].toInt()
                                val a = abs(s)
                                if (a > peak) peak = a
                                byteBuf[i * 2] = (s and 0xFF).toByte()
                                byteBuf[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                            }
                            latestAmplitude = (peak / 32767f).coerceIn(0f, 1f)
                            fos.write(byteBuf, 0, readShorts * 2)
                            totalDataBytes += readShorts * 2L
                        }
                    }
                    fos.flush()
                } catch (_: Exception) {
                    onError?.invoke("রেকর্ডিং লেখায় সমস্যা হয়েছে")
                } finally {
                    latestAmplitude = 0f
                    try { fos?.close() } catch (_: Exception) {}
                    try { audioRecord.stop() } catch (_: Exception) {}
                    try { audioRecord.release() } catch (_: Exception) {}
                    try {
                        if (totalDataBytes > 0L) {
                            patchWavHeader(outputFile, totalDataBytes, sampleRate, 1, 16)
                        } else {
                            outputFile.delete()
                        }
                    } catch (_: Exception) {}
                }
            }
            true
        } catch (_: SecurityException) {
            isRecording = false
            onError?.invoke("মাইক্রোফোন অনুমতি পাওয়া যায়নি")
            false
        } catch (_: Exception) {
            isRecording = false
            onError?.invoke("ভয়েস রেকর্ড শুরু করা যায়নি")
            false
        }
    }

    /**
     * Stops active recording cleanly and returns (file, durationMs) or null if nothing captured.
     */
    fun stopRecording(): Pair<File, Long>? {
        if (!isRecording) return null
        val elapsed = (System.currentTimeMillis() - startWallMs).coerceAtLeast(0L)
        val outFile = currentOutputFile
        isRecording = false
        try {
            recorderThread?.join(1200L)
        } catch (_: InterruptedException) {}
        recorderThread = null
        currentOutputFile = null
        return if (outFile != null && outFile.exists() && outFile.length() > 44L) {
            val dur = computeWavDurationMs(outFile).takeIf { it > 0L } ?: elapsed
            outFile to dur
        } else {
            null
        }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 44100

        fun buildVoiceAudioFile(context: Context, draftId: String, takeId: String? = null): File {
            val dir = File(context.filesDir, "board_audio").apply { mkdirs() }
            val safeDraft = draftId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val safeTake = takeId?.replace(Regex("[^a-zA-Z0-9_-]"), "_") ?: "main"
            return File(dir, "voice_${safeDraft}_${safeTake}.wav")
        }

        fun patchWavHeader(
            file: File,
            dataLengthBytes: Long,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int
        ) {
            val byteRate = sampleRate.toLong() * channels * bitsPerSample / 8L
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt((36L + dataLengthBytes).toInt())
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1.toShort()) // PCM format
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate.toInt())
                putShort(blockAlign)
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataLengthBytes.toInt())
            }.array()
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0L)
                raf.write(header)
            }
        }

        fun computeWavDurationMs(file: File): Long {
            if (!file.exists() || file.length() <= 44L) return 0L
            return try {
                RandomAccessFile(file, "r").use { raf ->
                    val hdr = ByteArray(44)
                    raf.readFully(hdr)
                    val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
                    val byteRate = bb.getInt(28)
                    val dataBytes = (file.length() - 44L).coerceAtLeast(0L)
                    if (byteRate > 0) (dataBytes * 1000L) / byteRate else 0L
                }
            } catch (_: Exception) {
                0L
            }
        }

        /**
         * Reads a 16-bit PCM mono WAV file directly into normalized Float samples (-1..1),
         * linearly resampling if needed to match [targetSampleRate].
         */
        fun readWavToMonoPcm(path: String, targetSampleRate: Int = DEFAULT_SAMPLE_RATE): FloatArray {
            val file = File(path)
            if (!file.exists() || file.length() <= 44L) return FloatArray(0)
            return try {
                val bytes = file.readBytes()
                if (bytes.size <= 44) return FloatArray(0)
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                val channels = bb.getShort(22).toInt().coerceAtLeast(1)
                val srcRate = bb.getInt(24).coerceAtLeast(8000)
                val bits = bb.getShort(34).toInt()
                if (bits != 16) return FloatArray(0)

                val dataStart = findDataChunkOffset(bytes)
                val availBytes = bytes.size - dataStart
                val bytesPerFrame = channels * 2
                val frameCount = availBytes / bytesPerFrame
                if (frameCount <= 0) return FloatArray(0)

                val mono = FloatArray(frameCount)
                var idx = dataStart
                for (i in 0 until frameCount) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        val lo = bytes[idx].toInt() and 0xFF
                        val hi = bytes[idx + 1].toInt()
                        val sample = (hi shl 8) or lo
                        sum += sample / 32768f
                        idx += 2
                    }
                    mono[i] = (sum / channels).coerceIn(-1f, 1f)
                }

                if (srcRate == targetSampleRate) {
                    mono
                } else {
                    val outLen = ((frameCount.toLong() * targetSampleRate) / srcRate).toInt().coerceAtLeast(1)
                    FloatArray(outLen) { o ->
                        val srcPos = (o.toDouble() * srcRate) / targetSampleRate
                        val i0 = srcPos.toInt().coerceIn(0, mono.lastIndex)
                        val i1 = (i0 + 1).coerceIn(0, mono.lastIndex)
                        val frac = (srcPos - i0).toFloat()
                        mono[i0] * (1f - frac) + mono[i1] * frac
                    }
                }
            } catch (_: Exception) {
                FloatArray(0)
            }
        }

        private fun findDataChunkOffset(bytes: ByteArray): Int {
            var pos = 12
            while (pos + 8 <= bytes.size) {
                val id = String(bytes, pos, 4, Charsets.US_ASCII)
                val size = ByteBuffer.wrap(bytes, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                if (id == "data") return pos + 8
                if (size < 0) break
                pos += 8 + size
            }
            return 44.coerceAtMost(bytes.size)
        }

        /**
         * Pure math: builds a smooth per-sample music ducking envelope (gain in [duckedGain, 1.0]).
         * When voice RMS exceeds [threshold], background music ducks gently down to [duckedGain]
         * so the teacher's voice always stays crystal clear.
         */
        fun computeMusicDuckingEnvelope(
            voicePcm: FloatArray,
            sampleRate: Int = DEFAULT_SAMPLE_RATE,
            duckedGain: Float = 0.22f,
            threshold: Float = 0.025f
        ): FloatArray {
            if (voicePcm.isEmpty()) return FloatArray(0)
            val env = FloatArray(voicePcm.size)
            val windowSamples = (sampleRate * 0.03f).toInt().coerceAtLeast(16)
            var currentGain = 1.0f
            val attackCoeff = 0.004f
            val releaseCoeff = 0.0005f

            var pos = 0
            while (pos < voicePcm.size) {
                val end = (pos + windowSamples).coerceAtMost(voicePcm.size)
                var sumSq = 0.0
                for (i in pos until end) {
                    val v = voicePcm[i]
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / (end - pos).coerceAtLeast(1)).toFloat()
                val targetGain = if (rms >= threshold) duckedGain else 1.0f
                val coeff = if (targetGain < currentGain) attackCoeff else releaseCoeff
                for (i in pos until end) {
                    currentGain += (targetGain - currentGain) * coeff
                    env[i] = currentGain.coerceIn(duckedGain, 1.0f)
                }
                pos = end
            }
            return env
        }
    }
}
