package com.example.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat as AndroidMediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.util.Random
import kotlin.math.sin

/**
 * Procedural ASMR Sketching Sound Generator & Multiplexer.
 * Synthesizes realistic graphite pencil-on-paper friction scratching sound
 * ("shhh-krrr-chk") with paper grain tooth texture and rhythmic sketching strokes.
 * 
 * Works completely offline with zero external assets required.
 * Provides real-time streaming AudioTrack playback for in-app preview
 * and perfectly interleaved AAC audio track multiplexing for MP4 video export!
 */
object AsmrSketchAudioGenerator {
  private const val TAG = "AsmrAudio"
  const val SAMPLE_RATE = 44100

  // Real-time Preview Streaming Engine
  @Volatile private var isStreaming = false
  private var streamTrack: AudioTrack? = null
  private var streamThread: Thread? = null
  private var currentVolume = 0.85f

  // Pre-synthesized 4.0 second realistic pencil sketch loop buffer (PCM 16-bit Mono)
  private val loopPcmData: ByteArray by lazy {
    generateRealisticPencilSketchPcm(durationSeconds = 4.0f, sampleRate = SAMPLE_RATE)
  }

  /**
   * Generates PCM 16-bit Mono audio bytes mimicking realistic graphite sketching on paper.
   */
  fun generateRealisticPencilSketchPcm(
    durationSeconds: Float,
    sampleRate: Int = SAMPLE_RATE,
    activeDrawingDurationSeconds: Float = durationSeconds
  ): ByteArray {
    val totalSamples = (durationSeconds * sampleRate).toInt().coerceAtLeast(sampleRate)
    val activeSamples = (activeDrawingDurationSeconds.coerceIn(0f, durationSeconds) * sampleRate).toInt()
    val fadeSamples = (sampleRate * 0.35f).toInt().coerceAtLeast(1)
    val pcmBytes = ByteArray(totalSamples * 2)
    val random = Random(42L) // Stable seed for pleasant natural texture

    // Two-pole bandpass filter state for crisp paper friction resonance (~2400 Hz)
    var filterState1 = 0.0
    var filterState2 = 0.0
    val cutoff = 2400.0 / sampleRate
    val resonance = 0.82

    // Stroke rhythm generator (rhythmic sketching strokes of 100ms - 250ms)
    var strokePhase = 0
    var currentStrokeLength = (sampleRate * 0.16).toInt()
    var strokeType = 0 // 0: quick hatch, 1: slow curved shade, 2: micro tap

    for (i in 0 until totalSamples) {
      // 1. Raw paper grain friction noise
      val rawNoise = (random.nextDouble() * 2.0 - 1.0)

      // 2. Bandpass filtering for paper acoustic tooth frequency
      filterState1 += cutoff * (rawNoise - filterState1 + resonance * (filterState1 - filterState2))
      filterState2 += cutoff * (filterState1 - filterState2)
      val paperFriction = filterState2

      // 3. Sketch stroke rhythm envelope
      strokePhase++
      if (strokePhase >= currentStrokeLength) {
        strokePhase = 0
        strokeType = (strokeType + 1) % 4
        currentStrokeLength = when (strokeType) {
          0 -> (sampleRate * (0.08 + random.nextDouble() * 0.08)).toInt() // Fast hatch stroke
          1 -> (sampleRate * (0.18 + random.nextDouble() * 0.12)).toInt() // Long shading stroke
          2 -> (sampleRate * (0.05 + random.nextDouble() * 0.04)).toInt() // Brief pause / pen lift
          else -> (sampleRate * (0.14 + random.nextDouble() * 0.10)).toInt() // Gentle swirl
        }
      }

      // Stroke amplitude envelope (attack, sustain, decay, lift)
      val progressInStroke = strokePhase.toFloat() / currentStrokeLength.toFloat()
      val envelope = if (strokeType == 2) {
        0.05f // Pen lift (faint contact whisper)
      } else {
        when {
          progressInStroke < 0.15f -> progressInStroke / 0.15f
          progressInStroke > 0.80f -> (1.0f - progressInStroke) / 0.20f
          else -> 0.85f + 0.15f * sin(progressInStroke * Math.PI).toFloat()
        }
      }

      // 4. Subtle paper tooth crunch modulation + smooth fade-out into final hold silence
      val holdFade = when {
        i >= activeSamples -> 0f
        i > activeSamples - fadeSamples -> ((activeSamples - i).toFloat() / fadeSamples.toFloat()).coerceIn(0f, 1f)
        else -> 1.0f
      }
      val paperTooth = 0.75f + 0.25f * (random.nextFloat())
      val sampleValue = (paperFriction * envelope * paperTooth * holdFade * 0.72).coerceIn(-0.99, 0.99)
      val shortSample = (sampleValue * 32767.0).toInt().toShort()

      val byteIdx = i * 2
      pcmBytes[byteIdx] = (shortSample.toInt() and 0xFF).toByte()
      pcmBytes[byteIdx + 1] = ((shortSample.toInt() shr 8) and 0xFF).toByte()
    }

    return pcmBytes
  }

  /**
   * Starts playing continuous real-time ASMR pencil sketching sound during preview playback.
   * Uses AudioTrack in MODE_STREAM with a dedicated background thread for 100% reliable,
   * gapless infinite playback that never cuts off midway!
   */
  @Synchronized
  fun startPreviewSound(volume: Float = 0.85f) {
    currentVolume = volume.coerceIn(0f, 1f)

    if (isStreaming && streamTrack != null) {
      try {
        streamTrack?.setVolume(currentVolume)
      } catch (e: Exception) {}
      return
    }

    try {
      val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

      val audioFormat = AudioFormat.Builder()
        .setSampleRate(SAMPLE_RATE)
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
        .build()

      val minBufSize = AudioTrack.getMinBufferSize(
        SAMPLE_RATE,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT
      ).coerceAtLeast(8192)

      val track = AudioTrack.Builder()
        .setAudioAttributes(audioAttributes)
        .setAudioFormat(audioFormat)
        .setBufferSizeInBytes(minBufSize * 2)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()

      track.setVolume(currentVolume)
      track.play()
      streamTrack = track
      isStreaming = true

      streamThread = Thread({
        val chunk = ByteArray(4096)
        var pcmIdx = 0
        val pcmSize = loopPcmData.size

        while (isStreaming) {
          for (i in chunk.indices) {
            chunk[i] = loopPcmData[pcmIdx]
            pcmIdx = (pcmIdx + 1) % pcmSize
          }
          val written = streamTrack?.write(chunk, 0, chunk.size) ?: -1
          if (written < 0) break
        }
      }, "AsmrAudioStreamingThread").apply {
        isDaemon = true
        priority = Thread.NORM_PRIORITY
        start()
      }
    } catch (e: Exception) {
      Log.w(TAG, "Unable to start preview ASMR sound: ${e.message}")
    }
  }

  /**
   * Pauses the ASMR sound when preview playback pauses or ends.
   */
  @Synchronized
  fun pausePreviewSound() {
    isStreaming = false
    try {
      streamThread?.interrupt()
      streamThread = null
      streamTrack?.pause()
      streamTrack?.flush()
    } catch (e: Exception) {
      Log.w(TAG, "Unable to pause preview ASMR sound: ${e.message}")
    }
  }

  /**
   * Updates playback volume dynamically.
   */
  @Synchronized
  fun setVolume(volume: Float) {
    currentVolume = volume.coerceIn(0f, 1f)
    try {
      streamTrack?.setVolume(currentVolume)
    } catch (e: Exception) {}
  }

  /**
   * Stops and releases the streaming AudioTrack resources.
   */
  @Synchronized
  fun release() {
    isStreaming = false
    try {
      streamThread?.interrupt()
      streamThread = null
      streamTrack?.stop()
      streamTrack?.release()
    } catch (e: Exception) {}
    streamTrack = null
  }

  /**
   * Data holder for in-memory encoded AAC audio packet.
   */
  private class AacPacket(
    val data: ByteBuffer,
    val info: MediaCodec.BufferInfo
  )

  /**
   * Multiplexes ASMR sketching audio track into an exported MP4 video file.
   * Guarantees audio stays synchronized right to the very last frame of the video
   * by interleaving video and audio samples chronologically into MediaMuxer!
   */
  fun addAsmrAudioToMp4(
    videoOnlyFile: File,
    outputWithAudioFile: File,
    durationSeconds: Float,
    activeDrawingDurationSeconds: Float = durationSeconds
  ): Boolean {
    var muxer: MediaMuxer? = null
    var extractor: MediaExtractor? = null
    var audioCodec: MediaCodec? = null

    try {
      extractor = MediaExtractor()
      extractor.setDataSource(videoOnlyFile.absolutePath)

      // 1. Find video track in raw MP4 file
      var videoTrackIndexInExtractor = -1
      var videoFormat: AndroidMediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(AndroidMediaFormat.KEY_MIME) ?: ""
        if (mime.startsWith("video/")) {
          videoTrackIndexInExtractor = i
          videoFormat = format
          break
        }
      }

      if (videoTrackIndexInExtractor < 0 || videoFormat == null) {
        return false
      }

      extractor.selectTrack(videoTrackIndexInExtractor)

      // Query actual video duration to ensure audio covers 100% of the video duration plus cushion
      val extractorDurationUs = if (videoFormat.containsKey(AndroidMediaFormat.KEY_DURATION)) {
        videoFormat.getLong(AndroidMediaFormat.KEY_DURATION)
      } else {
        (durationSeconds * 1_000_000).toLong()
      }
      val actualAudioDurationSec = maxOf(
        durationSeconds,
        (extractorDurationUs / 1_000_000f) + 1.2f
      ).coerceAtLeast(2.0f)

      // 2. Generate Realistic ASMR PCM Audio covering full video length (silent during final hold)
      val pcmData = generateRealisticPencilSketchPcm(
        durationSeconds = actualAudioDurationSec,
        sampleRate = SAMPLE_RATE,
        activeDrawingDurationSeconds = activeDrawingDurationSeconds.coerceIn(0f, actualAudioDurationSec)
      )
      val mimeAudio = AndroidMediaFormat.MIMETYPE_AUDIO_AAC
      val audioBitRate = 64_000

      val audioFormat = AndroidMediaFormat.createAudioFormat(mimeAudio, SAMPLE_RATE, 1).apply {
        setInteger(AndroidMediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        setInteger(AndroidMediaFormat.KEY_BIT_RATE, audioBitRate)
        setInteger(AndroidMediaFormat.KEY_MAX_INPUT_SIZE, 16384)
      }

      audioCodec = MediaCodec.createEncoderByType(mimeAudio)
      audioCodec.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      audioCodec.start()

      // 3. Encode PCM to AAC Packets in memory
      val aacPackets = mutableListOf<AacPacket>()
      var aacOutputFormat: AndroidMediaFormat? = null

      val bufferInfo = MediaCodec.BufferInfo()
      var pcmOffset = 0
      var isInputDone = false
      var isOutputDone = false
      val inputBufferCapacity = 4096

      while (!isOutputDone) {
        if (!isInputDone) {
          val inputIndex = audioCodec.dequeueInputBuffer(10_000)
          if (inputIndex >= 0) {
            val inputBuffer = audioCodec.getInputBuffer(inputIndex)
            if (inputBuffer != null) {
              inputBuffer.clear()
              val remaining = pcmData.size - pcmOffset
              if (remaining <= 0) {
                audioCodec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                isInputDone = true
              } else {
                val chunkSize = remaining.coerceAtMost(inputBufferCapacity)
                inputBuffer.put(pcmData, pcmOffset, chunkSize)
                val ptsUs = (pcmOffset.toDouble() / (SAMPLE_RATE * 2) * 1_000_000).toLong()
                audioCodec.queueInputBuffer(inputIndex, 0, chunkSize, ptsUs, 0)
                pcmOffset += chunkSize
              }
            }
          }
        }

        val outputIndex = audioCodec.dequeueOutputBuffer(bufferInfo, 10_000)
        if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          aacOutputFormat = audioCodec.outputFormat
        } else if (outputIndex >= 0) {
          if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            isOutputDone = true
          }
          if (bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
            val encodedData = audioCodec.getOutputBuffer(outputIndex)
            if (encodedData != null) {
              val copyBuf = ByteBuffer.allocate(bufferInfo.size)
              encodedData.position(bufferInfo.offset)
              encodedData.limit(bufferInfo.offset + bufferInfo.size)
              copyBuf.put(encodedData)
              copyBuf.flip()

              val infoCopy = MediaCodec.BufferInfo().apply {
                set(0, bufferInfo.size, bufferInfo.presentationTimeUs, bufferInfo.flags)
              }
              aacPackets.add(AacPacket(copyBuf, infoCopy))
            }
          }
          audioCodec.releaseOutputBuffer(outputIndex, false)
        }
      }

      if (aacOutputFormat == null || aacPackets.isEmpty()) {
        return false
      }

      // 4. Initialize MediaMuxer with both tracks
      muxer = MediaMuxer(outputWithAudioFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val muxVideoTrackIndex = muxer.addTrack(videoFormat)
      val muxAudioTrackIndex = muxer.addTrack(aacOutputFormat)
      muxer.start()

      // 5. Interleaved Chronological Writing across Video and Audio
      // This strictly prevents MediaMuxer buffer overflow and sample dropping,
      // guaranteeing audio plays continuously to the very last frame of the video!
      val maxVideoBufSize = videoFormat.getInteger(AndroidMediaFormat.KEY_MAX_INPUT_SIZE, 1024 * 1024)
      val videoBuffer = ByteBuffer.allocate(maxVideoBufSize)
      val videoSampleInfo = MediaCodec.BufferInfo()

      var audioIdx = 0
      var hasMoreVideo = true

      while (hasMoreVideo || audioIdx < aacPackets.size) {
        val nextVideoTimeUs = if (hasMoreVideo) extractor.sampleTime else Long.MAX_VALUE
        val nextAudioTimeUs = if (audioIdx < aacPackets.size) aacPackets[audioIdx].info.presentationTimeUs else Long.MAX_VALUE

        if (hasMoreVideo && (nextVideoTimeUs <= nextAudioTimeUs || audioIdx >= aacPackets.size)) {
          videoSampleInfo.offset = 0
          videoSampleInfo.size = extractor.readSampleData(videoBuffer, 0)
          if (videoSampleInfo.size >= 0) {
            videoSampleInfo.presentationTimeUs = extractor.sampleTime
            videoSampleInfo.flags = extractor.sampleFlags
            muxer.writeSampleData(muxVideoTrackIndex, videoBuffer, videoSampleInfo)
            extractor.advance()
          } else {
            hasMoreVideo = false
          }
        } else if (audioIdx < aacPackets.size) {
          val packet = aacPackets[audioIdx]
          muxer.writeSampleData(muxAudioTrackIndex, packet.data, packet.info)
          audioIdx++
        } else {
          break
        }
      }

      return true
    } catch (e: Exception) {
      Log.e(TAG, "Error multiplexing ASMR audio into MP4: ${e.message}", e)
      return false
    } finally {
      try {
        extractor?.release()
      } catch (e: Exception) {}
      try {
        audioCodec?.stop()
        audioCodec?.release()
      } catch (e: Exception) {}
      try {
        muxer?.stop()
        muxer?.release()
      } catch (e: Exception) {}
    }
  }

  private fun AndroidMediaFormat.getInteger(key: String, defaultValue: Int): Int {
    return if (containsKey(key)) getInteger(key) else defaultValue
  }
}
