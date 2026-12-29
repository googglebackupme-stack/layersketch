package com.example.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat as AndroidMediaFormat
import android.media.MediaMuxer
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.model.DrawingToolType
import com.example.model.PaperTextureType
import com.example.model.StudioAudioConfig
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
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

  // Real-time Custom Music Preview Player
  private var musicPlayer: MediaPlayer? = null
  private var loadedMusicUri: String? = null
  private var currentMusicVolume = 0.55f

  /**
   * Frame-accurate stroke snapshot sampled directly from the drawing timeline at 30fps.
   */
  data class StrokeAudioFrame(
    val isTouching: Boolean,
    val speedNorm: Float,
    val pressure: Float,
    val toolType: DrawingToolType,
    val isStrokeStart: Boolean,
    val deskCue: DeskAudioCue = DeskAudioCue.NONE
  )

  /**
   * Time-aligned tool segment used as fallback when frame-level samples are unavailable.
   */
  data class ToolAsmrSegment(
    val startSec: Float,
    val endSec: Float,
    val toolType: DrawingToolType
  )

  // Real-time stroke-synced streaming state (shared by preview & live canvas drawing)
  @Volatile private var liveIsTouching = false
  @Volatile private var liveSpeedNorm = 0.0f
  @Volatile private var livePressure = 0.65f
  @Volatile private var liveToolType = DrawingToolType.PENCIL
  @Volatile private var livePaperTexture = PaperTextureType.COLD_PRESS
  @Volatile private var liveTapSamplesRemaining = 0
  @Volatile private var liveActiveUntilMs = 0L

  /**
   * Result metadata from MP4 audio mixing.
   */
  data class MixResult(
    val success: Boolean,
    val customMusicMixed: Boolean,
    val customMusicFailed: Boolean = false
  )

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
   * Updates real-time stroke state for instant stroke-synced ASMR during preview or live canvas drawing.
   */
  fun updateLiveStrokeState(
    isTouching: Boolean,
    speedNorm: Float,
    pressure: Float,
    toolType: DrawingToolType,
    paperTexture: PaperTextureType,
    isStrokeStart: Boolean = false,
    volume: Float = currentVolume,
    holdMs: Long = 160L
  ) {
    currentVolume = volume.coerceIn(0f, 1f)
    liveIsTouching = isTouching
    liveSpeedNorm = speedNorm.coerceIn(0f, 1f)
    livePressure = pressure.coerceIn(0.15f, 1f)
    liveToolType = toolType
    livePaperTexture = paperTexture
    if (isStrokeStart && isTouching) {
      liveTapSamplesRemaining = (SAMPLE_RATE * 0.022f).toInt()
    }
    if (isTouching) {
      liveActiveUntilMs = System.currentTimeMillis() + holdMs
    }
    if (!isStreaming) {
      if (isTouching) {
        startPreviewSound(currentVolume)
      }
    } else {
      try { streamTrack?.setVolume(currentVolume) } catch (_: Exception) {}
    }
  }

  /**
   * Starts playing low-latency, real-time stroke-synced ASMR sound via AudioTrack MODE_STREAM.
   * Responds instantaneously to pen touchdown, velocity, pressure, tool, paper texture, and pen lifts!
   */
  @Synchronized
  fun startPreviewSound(volume: Float = 0.85f) {
    currentVolume = volume.coerceIn(0f, 1f)

    if (isStreaming && streamTrack != null) {
      try { streamTrack?.setVolume(currentVolume) } catch (_: Exception) {}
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
      ).coerceAtLeast(4096)

      val track = AudioTrack.Builder()
        .setAudioAttributes(audioAttributes)
        .setAudioFormat(audioFormat)
        .setBufferSizeInBytes((minBufSize * 1.5f).toInt().coerceAtLeast(4096))
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()

      track.setVolume(currentVolume)
      track.play()
      streamTrack = track
      isStreaming = true

      streamThread = Thread({
        val sampleChunk = 1024 // ~23ms low-latency buffer
        val byteChunk = ByteArray(sampleChunk * 2)
        val rng = Random(2026L)
        var f1 = 0.0
        var f2 = 0.0
        var curCut = 2400.0 / SAMPLE_RATE
        var curRes = 0.80
        var env = 0f

        while (isStreaming) {
          val now = System.currentTimeMillis()
          val touching = liveIsTouching && (liveActiveUntilMs == 0L || now <= liveActiveUntilMs)
          val speed = liveSpeedNorm
          val press = livePressure
          val tool = toolAcousticParams(liveToolType)
          val paper = paperAcousticMod(livePaperTexture)

          val targetGain = if (touching) {
            (tool.gain * paper.gainMult * (0.45 + speed * 0.55) * (0.55 + press * 0.45)).toFloat().coerceIn(0f, 1.25f)
          } else 0f

          val speedPitch = 0.82 + speed * 0.46
          val targetCut = ((tool.cutoffHz * paper.cutoffMult * speedPitch).coerceIn(320.0, 5600.0)) / SAMPLE_RATE
          val targetRes = (tool.resonance * paper.resMult).coerceIn(0.45, 0.92)
          val toothAmt = (tool.toothAmount * paper.toothMult).coerceIn(0.05f, 0.65f)

          for (i in 0 until sampleChunk) {
            curCut += (targetCut - curCut) * 0.02
            curRes += (targetRes - curRes) * 0.02
            // Fast tactile attack (~6ms), smooth natural pen-lift decay (~18ms)
            val envCoeff = if (targetGain > env) 0.012f else 0.0022f
            env += (targetGain - env) * envCoeff

            val raw = rng.nextDouble() * 2.0 - 1.0
            f1 += curCut * (raw - f1 + curRes * (f1 - f2))
            f2 += curCut * (f1 - f2)

            // Crisp soft paper-tap transient right when pen lands
            var tap = 0.0
            val tapRem = liveTapSamplesRemaining
            if (tapRem > 0) {
              val norm = tapRem.toFloat() / (SAMPLE_RATE * 0.022f)
              tap = (rng.nextDouble() * 2.0 - 1.0) * 0.36 * norm * norm
              liveTapSamplesRemaining = tapRem - 1
            }

            val tooth = (1f - toothAmt) + toothAmt * rng.nextFloat()
            val sampleVal = ((f2 * env * tooth) + tap * paper.tapMult).coerceIn(-0.98, 0.98)
            val s = (sampleVal * 32767.0).toInt().toShort()
            val bi = i * 2
            byteChunk[bi] = (s.toInt() and 0xFF).toByte()
            byteChunk[bi + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
          }

          val written = streamTrack?.write(byteChunk, 0, byteChunk.size) ?: -1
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
    liveIsTouching = false
    liveActiveUntilMs = 0L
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
    releaseCustomMusicPreview()
  }

  // =====================================================================
  // CUSTOM BACKGROUND MUSIC LIVE PREVIEW (MediaPlayer, zero permissions)
  // =====================================================================

  @Synchronized
  fun startCustomMusicPreview(context: Context, uriString: String?, volume: Float) {
    currentMusicVolume = volume.coerceIn(0f, 1f)
    if (uriString.isNullOrBlank()) {
      pauseCustomMusicPreview()
      return
    }
    try {
      if (musicPlayer != null && loadedMusicUri == uriString) {
        musicPlayer?.setVolume(currentMusicVolume, currentMusicVolume)
        if (musicPlayer?.isPlaying != true) {
          musicPlayer?.start()
        }
        return
      }
      releaseCustomMusicPreview()
      val mp = MediaPlayer().apply {
        setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        )
        setDataSource(context, Uri.parse(uriString))
        isLooping = true
        setVolume(currentMusicVolume, currentMusicVolume)
        prepare()
        start()
      }
      musicPlayer = mp
      loadedMusicUri = uriString
    } catch (e: Exception) {
      Log.w(TAG, "Custom music preview failed: ${e.message}")
      releaseCustomMusicPreview()
    }
  }

  @Synchronized
  fun setCustomMusicVolume(volume: Float) {
    currentMusicVolume = volume.coerceIn(0f, 1f)
    try {
      musicPlayer?.setVolume(currentMusicVolume, currentMusicVolume)
    } catch (_: Exception) {}
  }

  @Synchronized
  fun pauseCustomMusicPreview() {
    try {
      if (musicPlayer?.isPlaying == true) {
        musicPlayer?.pause()
      }
    } catch (_: Exception) {}
  }

  @Synchronized
  fun releaseCustomMusicPreview() {
    try {
      musicPlayer?.stop()
      musicPlayer?.release()
    } catch (_: Exception) {}
    musicPlayer = null
    loadedMusicUri = null
  }

  // =====================================================================
  // TOOL-SPECIFIC PROCEDURAL ASMR SYNTHESIZER
  // =====================================================================

  /**
   * Generates mono 16-bit PCM ASMR audio that dynamically switches acoustic texture
   * based on the actual DrawingToolType being used at each timestamp!
   * Silent before [activeStartSec] (flash hook) and smoothly faded to silence after [activeEndSec] (10s hold).
   */
  fun generateToolSpecificAsmrPcm(
    durationSeconds: Float,
    activeStartSec: Float,
    activeEndSec: Float,
    toolSegments: List<ToolAsmrSegment>,
    sampleRate: Int = SAMPLE_RATE
  ): ShortArray {
    val totalSamples = (durationSeconds * sampleRate).toInt().coerceAtLeast(sampleRate)
    val startSample = (activeStartSec.coerceIn(0f, durationSeconds) * sampleRate).toInt()
    val endSample = (activeEndSec.coerceIn(activeStartSec, durationSeconds) * sampleRate).toInt()
    val fadeSamples = (sampleRate * 0.35f).toInt().coerceAtLeast(1)
    val out = ShortArray(totalSamples)
    val random = Random(1337L)

    var filterState1 = 0.0
    var filterState2 = 0.0
    var segIdx = 0
    var strokePhase = 0
    var currentStrokeLen = (sampleRate * 0.14).toInt()
    var strokeType = 0

    var curCutoff = 2400.0 / sampleRate
    var curRes = 0.80
    var curGain = 0.70

    for (i in 0 until totalSamples) {
      if (i < startSample || i >= endSample) {
        out[i] = 0
        continue
      }
      val tSec = i.toFloat() / sampleRate.toFloat()
      while (segIdx < toolSegments.size - 1 && tSec > toolSegments[segIdx].endSec) {
        segIdx++
      }
      val tool = toolSegments.getOrNull(segIdx)?.toolType ?: DrawingToolType.PENCIL

      val (targetCutoffHz, targetRes, targetGain, toothAmt, liftFloor) = toolAcousticParams(tool)
      val targetCut = targetCutoffHz / sampleRate
      // Smoothly crossfade filter parameters so tool switches never click/pop
      curCutoff += (targetCut - curCutoff) * 0.004
      curRes += (targetRes - curRes) * 0.004
      curGain += (targetGain - curGain) * 0.004

      val rawNoise = (random.nextDouble() * 2.0 - 1.0)
      filterState1 += curCutoff * (rawNoise - filterState1 + curRes * (filterState1 - filterState2))
      filterState2 += curCutoff * (filterState1 - filterState2)
      val friction = filterState2

      strokePhase++
      if (strokePhase >= currentStrokeLen) {
        strokePhase = 0
        strokeType = (strokeType + 1) % 4
        val lenScale = when (tool) {
          DrawingToolType.WATERCOLOR, DrawingToolType.BRUSH_PEN, DrawingToolType.AIRBRUSH -> 1.65
          DrawingToolType.TECH_PEN, DrawingToolType.HAIR_PEN, DrawingToolType.DIP_PEN -> 0.78
          else -> 1.0
        }
        currentStrokeLen = when (strokeType) {
          0 -> (sampleRate * (0.08 + random.nextDouble() * 0.08) * lenScale).toInt().coerceAtLeast(1200)
          1 -> (sampleRate * (0.17 + random.nextDouble() * 0.11) * lenScale).toInt().coerceAtLeast(1600)
          2 -> (sampleRate * (0.04 + random.nextDouble() * 0.04)).toInt().coerceAtLeast(800)
          else -> (sampleRate * (0.13 + random.nextDouble() * 0.10) * lenScale).toInt().coerceAtLeast(1400)
        }
      }

      val p = strokePhase.toFloat() / currentStrokeLen.toFloat()
      val env = if (strokeType == 2) {
        liftFloor
      } else {
        when {
          p < 0.14f -> p / 0.14f
          p > 0.80f -> (1f - p) / 0.20f
          else -> 0.84f + 0.16f * sin(p * Math.PI).toFloat()
        }
      }

      val startFade = if (i < startSample + fadeSamples) {
        ((i - startSample).toFloat() / fadeSamples).coerceIn(0f, 1f)
      } else 1f
      val endFade = if (i > endSample - fadeSamples) {
        ((endSample - i).toFloat() / fadeSamples).coerceIn(0f, 1f)
      } else 1f

      val tooth = (1f - toothAmt) + toothAmt * random.nextFloat()
      val sample = (friction * env * tooth * startFade * endFade * curGain).coerceIn(-0.98, 0.98)
      out[i] = (sample * 32767.0).toInt().toShort()
    }

    return out
  }

  private data class ToolAcoustic(
    val cutoffHz: Double,
    val resonance: Double,
    val gain: Double,
    val toothAmount: Float,
    val liftFloor: Float
  )

  private data class PaperAcousticMod(
    val cutoffMult: Double,
    val resMult: Double,
    val gainMult: Double,
    val toothMult: Float,
    val tapMult: Double
  )

  private fun paperAcousticMod(paperTexture: PaperTextureType): PaperAcousticMod = when (paperTexture) {
    PaperTextureType.SMOOTH -> PaperAcousticMod(1.18, 0.90, 0.78, 0.55f, 0.65)
    PaperTextureType.COLD_PRESS -> PaperAcousticMod(1.00, 1.00, 1.00, 1.00f, 1.00)
    PaperTextureType.ROUGH_CHARCOAL -> PaperAcousticMod(0.76, 1.08, 1.18, 1.48f, 1.25)
    PaperTextureType.VINTAGE_KRAFT -> PaperAcousticMod(0.88, 1.04, 1.08, 1.22f, 1.10)
    PaperTextureType.CANVAS_GRAIN -> PaperAcousticMod(0.82, 1.06, 1.04, 1.32f, 1.15)
    PaperTextureType.TONED_TAN, PaperTextureType.TONED_GRAY -> PaperAcousticMod(0.92, 1.02, 1.06, 1.16f, 1.05)
    PaperTextureType.DECKLE_COTTON -> PaperAcousticMod(0.80, 1.07, 1.12, 1.40f, 1.20)
    PaperTextureType.DOT_GRID, PaperTextureType.ISOMETRIC_GRID -> PaperAcousticMod(1.14, 0.92, 0.82, 0.64f, 0.72)
  }

  /**
   * Synthesizes exact frame-locked, stroke-synced, paper-texture-aware ASMR audio.
   * Every touchdown emits a subtle organic paper tap, speed & pressure drive pitch/volume,
   * and every pen lift fades naturally into authentic silence!
   */
  fun generateStrokeSyncedAsmrPcm(
    durationSeconds: Float,
    activeStartSec: Float,
    activeEndSec: Float,
    strokeFrames: List<StrokeAudioFrame>,
    videoFps: Int,
    paperTexture: PaperTextureType,
    sampleRate: Int = SAMPLE_RATE
  ): ShortArray {
    val totalSamples = (durationSeconds * sampleRate).toInt().coerceAtLeast(sampleRate)
    val startSample = (activeStartSec.coerceIn(0f, durationSeconds) * sampleRate).toInt()
    val endSample = (activeEndSec.coerceIn(activeStartSec, durationSeconds) * sampleRate).toInt()
    val endFadeSamples = (sampleRate * 0.25f).toInt().coerceAtLeast(1)
    val out = ShortArray(totalSamples)
    if (strokeFrames.isEmpty()) return out

    val random = Random(9001L)
    val paper = paperAcousticMod(paperTexture)
    val tapTotalSamples = (sampleRate * 0.022f).toInt().coerceAtLeast(1)

    var f1 = 0.0
    var f2 = 0.0
    var curCut = 2400.0 / sampleRate
    var curRes = 0.80
    var env = 0f
    var lastFrameIdx = -1
    var tapSamplesLeft = 0
    var trayCueSamplesLeft = 0
    var activeTrayCue = DeskAudioCue.NONE
    var waterCueSamplesLeft = 0
    var dipCueSamplesLeft = 0
    var trayCueLen = (sampleRate * 0.055f).toInt().coerceAtLeast(1)
    val waterCueLen = (sampleRate * 0.190f).toInt().coerceAtLeast(1)
    val dipCueLen = (sampleRate * 0.080f).toInt().coerceAtLeast(1)
    var lastDeskCue = DeskAudioCue.NONE
    var grainPulse = 0

    for (i in startSample until endSample) {
      val drawSec = (i - startSample).toFloat() / sampleRate.toFloat()
      val frameIdx = (drawSec * videoFps).toInt().coerceIn(0, strokeFrames.lastIndex)
      val fr = strokeFrames[frameIdx]

      if (frameIdx != lastFrameIdx) {
        if (fr.isStrokeStart && fr.isTouching) {
          tapSamplesLeft = tapTotalSamples
        }
        if (fr.deskCue != DeskAudioCue.NONE && fr.deskCue != lastDeskCue) {
          when (fr.deskCue) {
            DeskAudioCue.TRAY_WOOD, DeskAudioCue.TRAY_METAL, DeskAudioCue.TRAY_CHALK, DeskAudioCue.TRAY_BRISTLE -> {
              activeTrayCue = fr.deskCue
              trayCueLen = when (fr.deskCue) {
                DeskAudioCue.TRAY_METAL -> (sampleRate * 0.036f).toInt().coerceAtLeast(1)
                DeskAudioCue.TRAY_BRISTLE -> (sampleRate * 0.068f).toInt().coerceAtLeast(1)
                else -> (sampleRate * 0.056f).toInt().coerceAtLeast(1)
              }
              trayCueSamplesLeft = trayCueLen
            }
            DeskAudioCue.WATER_SWISH -> waterCueSamplesLeft = waterCueLen
            DeskAudioCue.PAINT_DIP -> dipCueSamplesLeft = dipCueLen
            DeskAudioCue.NONE -> {}
          }
        }
        lastDeskCue = fr.deskCue
        lastFrameIdx = frameIdx
      }

      val tool = toolAcousticParams(fr.toolType)
      val targetGain = if (fr.isTouching) {
        val velBoost = 0.42 + fr.speedNorm.coerceIn(0f, 1f) * 0.62
        val presBoost = 0.55 + fr.pressure.coerceIn(0.15f, 1f) * 0.48
        (tool.gain * paper.gainMult * velBoost * presBoost).toFloat().coerceIn(0f, 1.3f)
      } else 0f

      val speedPitch = 0.80 + fr.speedNorm.coerceIn(0f, 1f) * 0.48
      val targetCut = ((tool.cutoffHz * paper.cutoffMult * speedPitch).coerceIn(320.0, 5800.0)) / sampleRate
      val targetRes = (tool.resonance * paper.resMult).coerceIn(0.45, 0.93)
      val toothAmt = (tool.toothAmount * paper.toothMult).coerceIn(0.05f, 0.65f)

      curCut += (targetCut - curCut) * 0.015
      curRes += (targetRes - curRes) * 0.015
      // Crisp attack (~6ms) on touch-down, smooth decay (~18ms) on pen lift
      val coeff = if (targetGain > env) 0.012f else 0.0020f
      env += (targetGain - env) * coeff

      val raw = random.nextDouble() * 2.0 - 1.0
      f1 += curCut * (raw - f1 + curRes * (f1 - f2))
      f2 += curCut * (f1 - f2)

      // Subtle paper fiber tooth micro-pulses scaled by paper roughness & brush character
      grainPulse = (grainPulse + 1) % 37
      val isCharcoalLike = fr.toolType == DrawingToolType.CHARCOAL ||
        fr.toolType == DrawingToolType.CHARCOAL_STICK ||
        fr.toolType == DrawingToolType.SANGUINE ||
        fr.toolType == DrawingToolType.CONTE
      val isNibLike = fr.toolType == DrawingToolType.DIP_PEN ||
        fr.toolType == DrawingToolType.TECH_PEN ||
        fr.toolType == DrawingToolType.HAIR_PEN
      val isBrushLike = fr.toolType == DrawingToolType.BRUSH_PEN ||
        fr.toolType == DrawingToolType.WATERCOLOR ||
        fr.toolType == DrawingToolType.BLENDER

      val gritBurst = when {
        isCharcoalLike && (grainPulse == 3 || grainPulse == 19) -> 1.38f + random.nextFloat() * 0.25f
        isNibLike && grainPulse % 9 == 0 -> 1.18f
        isBrushLike -> 0.92f + 0.14f * kotlin.math.sin(i * 0.008f)
        paperTexture == PaperTextureType.CANVAS_GRAIN && grainPulse < 5 -> 1.28f
        else -> 1.0f
      }
      val tooth = (1f - toothAmt) + toothAmt * random.nextFloat() * gritBurst

      // Soft paper-tap transient when nib lands at stroke start (crisper for G-pen/Qalam/mechanical, softer for brush/stump)
      var tap = 0.0
      if (tapSamplesLeft > 0) {
        val norm = tapSamplesLeft.toFloat() / tapTotalSamples.toFloat()
        val tapStrength = when {
          isNibLike -> 0.56
          isBrushLike -> 0.18
          isCharcoalLike -> 0.34
          else -> 0.40
        }
        tap = (random.nextDouble() * 2.0 - 1.0) * tapStrength * norm * norm * paper.tapMult
        tapSamplesLeft--
      }

      // Delicate harmonic reed/nib shimmer on sharp dry/wet strokes
      val scratchHarmonic = if (isNibLike && fr.isTouching) {
        (f1 - f2) * 0.22 * (0.4f + fr.speedNorm * 0.6f)
      } else 0.0

      // Material-specific studio desk ASMR cues (wood, metal, chalk, bristle, water jar swish, paint dip)
      var propCueSample = 0.0
      if (trayCueSamplesLeft > 0) {
        val elapsed = trayCueLen - trayCueSamplesLeft
        val u = elapsed.toDouble() / trayCueLen.toDouble()
        val noise = random.nextDouble() * 2.0 - 1.0
        propCueSample += when (activeTrayCue) {
          DeskAudioCue.TRAY_WOOD -> {
            val envCue = kotlin.math.exp(-u * 6.5)
            val knock = kotlin.math.sin(2.0 * Math.PI * 460.0 * elapsed / sampleRate) * 0.58 +
              kotlin.math.sin(2.0 * Math.PI * 910.0 * elapsed / sampleRate) * 0.24 +
              noise * 0.18 * (1.0 - u).coerceAtLeast(0.0)
            knock * envCue * 0.36
          }
          DeskAudioCue.TRAY_METAL -> {
            val envCue = kotlin.math.exp(-u * 10.5)
            val clink = kotlin.math.sin(2.0 * Math.PI * 1920.0 * elapsed / sampleRate) * 0.45 +
              kotlin.math.sin(2.0 * Math.PI * 3140.0 * elapsed / sampleRate) * 0.30 +
              noise * 0.22 * kotlin.math.exp(-u * 14.0)
            clink * envCue * 0.28
          }
          DeskAudioCue.TRAY_CHALK -> {
            val envCue = kotlin.math.exp(-u * 5.8)
            val thud = kotlin.math.sin(2.0 * Math.PI * 240.0 * elapsed / sampleRate) * 0.38 +
              noise * 0.48 * kotlin.math.exp(-u * 7.0)
            thud * envCue * 0.32
          }
          DeskAudioCue.TRAY_BRISTLE -> {
            val envCue = kotlin.math.sin(u * Math.PI) * kotlin.math.exp(-u * 2.2)
            noise * envCue * 0.18
          }
          else -> 0.0
        }
        trayCueSamplesLeft--
      }
      if (waterCueSamplesLeft > 0) {
        val elapsed = waterCueLen - waterCueSamplesLeft
        val u = elapsed.toDouble() / waterCueLen.toDouble()
        val envSwish = kotlin.math.sin(u * Math.PI) * (0.7 + 0.3 * kotlin.math.sin(u * Math.PI * 3.0))
        val glassRim = kotlin.math.sin(2.0 * Math.PI * 2380.0 * elapsed / sampleRate) * kotlin.math.exp(-u * 18.0) * 0.22
        val swishNoise = (random.nextDouble() * 2.0 - 1.0) * envSwish * 0.19
        val rippleTone = kotlin.math.sin(2.0 * Math.PI * (420.0 + u * 220.0) * elapsed / sampleRate) * envSwish * 0.08
        propCueSample += (glassRim + swishNoise + rippleTone)
        waterCueSamplesLeft--
      }
      if (dipCueSamplesLeft > 0) {
        val elapsed = dipCueLen - dipCueSamplesLeft
        val u = elapsed.toDouble() / dipCueLen.toDouble()
        val envCue = kotlin.math.sin(u * Math.PI) * kotlin.math.exp(-u * 3.2)
        val freq = 350.0 + u * 310.0
        propCueSample += kotlin.math.sin(2.0 * Math.PI * freq * elapsed / sampleRate) * envCue * 0.26
        dipCueSamplesLeft--
      }

      val tailFade = if (i > endSample - endFadeSamples) {
        ((endSample - i).toFloat() / endFadeSamples).coerceIn(0f, 1f)
      } else 1f

      val sample = (((f2 + scratchHarmonic) * env * tooth + tap + propCueSample) * tailFade).coerceIn(-0.98, 0.98)
      out[i] = (sample * 32767.0).toInt().toShort()
    }

    return out
  }

  private fun toolAcousticParams(tool: DrawingToolType): ToolAcoustic = when (tool) {
    DrawingToolType.CHARCOAL -> ToolAcoustic(1120.0, 0.72, 0.90, 0.40f, 0.08f)
    DrawingToolType.CHARCOAL_STICK -> ToolAcoustic(940.0, 0.68, 0.96, 0.48f, 0.11f)
    DrawingToolType.GRAPHITE_STICK -> ToolAcoustic(1680.0, 0.76, 0.80, 0.32f, 0.08f)
    DrawingToolType.CONTE -> ToolAcoustic(1320.0, 0.74, 0.84, 0.34f, 0.07f)
    DrawingToolType.SANGUINE -> ToolAcoustic(1480.0, 0.77, 0.88, 0.38f, 0.08f)
    DrawingToolType.COLORED_PENCIL -> ToolAcoustic(1980.0, 0.78, 0.70, 0.22f, 0.06f)
    DrawingToolType.MECH_PENCIL -> ToolAcoustic(3250.0, 0.88, 0.70, 0.26f, 0.04f)
    DrawingToolType.DIP_PEN -> ToolAcoustic(3850.0, 0.89, 0.68, 0.24f, 0.03f)
    DrawingToolType.TECH_PEN, DrawingToolType.HAIR_PEN ->
      ToolAcoustic(3520.0, 0.85, 0.62, 0.19f, 0.03f)
    DrawingToolType.BRUSH_PEN, DrawingToolType.WATERCOLOR ->
      ToolAcoustic(780.0, 0.56, 0.68, 0.10f, 0.12f)
    DrawingToolType.MARKER -> ToolAcoustic(1620.0, 0.88, 0.74, 0.17f, 0.06f)
    DrawingToolType.BLENDER, DrawingToolType.AIRBRUSH ->
      ToolAcoustic(620.0, 0.52, 0.60, 0.08f, 0.11f)
    DrawingToolType.ERASER -> ToolAcoustic(740.0, 0.75, 0.80, 0.32f, 0.08f)
    DrawingToolType.NEON_GLOW, DrawingToolType.HIGHLIGHT_PEN, DrawingToolType.PEN, DrawingToolType.METALLIC_GOLD_PEN ->
      ToolAcoustic(2900.0, 0.82, 0.60, 0.15f, 0.04f)
    DrawingToolType.FLAT_BRISTLE, DrawingToolType.DRY_FAN_BRUSH ->
      ToolAcoustic(980.0, 0.64, 0.78, 0.28f, 0.10f)
    DrawingToolType.PALETTE_KNIFE ->
      ToolAcoustic(1680.0, 0.84, 0.74, 0.30f, 0.08f)
    DrawingToolType.OIL_PASTEL ->
      ToolAcoustic(1180.0, 0.76, 0.90, 0.42f, 0.09f)
    DrawingToolType.SOFT_CHALK ->
      ToolAcoustic(1080.0, 0.70, 0.92, 0.46f, 0.10f)
    DrawingToolType.PENCIL, DrawingToolType.HATCHING ->
      ToolAcoustic(2400.0, 0.82, 0.76, 0.27f, 0.05f)
  }

  // =====================================================================
  // ZERO-DEPENDENCY CUSTOM MUSIC DECODER (MediaExtractor + MediaCodec)
  // =====================================================================

  private fun decodeAudioUriToMonoPcm(
    context: Context,
    uriString: String,
    targetSampleRate: Int,
    maxOutputSeconds: Float
  ): ShortArray? {
    var extractor: MediaExtractor? = null
    var decoder: MediaCodec? = null
    return try {
      extractor = MediaExtractor()
      extractor.setDataSource(context, Uri.parse(uriString), null)

      var audioTrackIdx = -1
      var srcFormat: AndroidMediaFormat? = null
      for (i in 0 until extractor.trackCount) {
        val fmt = extractor.getTrackFormat(i)
        val mime = fmt.getString(AndroidMediaFormat.KEY_MIME) ?: ""
        if (mime.startsWith("audio/")) {
          audioTrackIdx = i
          srcFormat = fmt
          break
        }
      }
      if (audioTrackIdx < 0 || srcFormat == null) return null

      extractor.selectTrack(audioTrackIdx)
      val mime = srcFormat.getString(AndroidMediaFormat.KEY_MIME) ?: return null
      val srcSampleRate = srcFormat.getInteger(AndroidMediaFormat.KEY_SAMPLE_RATE, targetSampleRate)
      val srcChannels = srcFormat.getInteger(AndroidMediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)

      decoder = MediaCodec.createDecoderByType(mime)
      decoder.configure(srcFormat, null, null, 0)
      decoder.start()

      val maxSrcSamples = ((maxOutputSeconds + 2.0f) * srcSampleRate).toInt().coerceAtLeast(srcSampleRate)
      val monoSrcList = ShortArray(maxSrcSamples)
      var monoSrcCount = 0

      val info = MediaCodec.BufferInfo()
      var inputDone = false
      var outputDone = false
      var idleLoops = 0

      while (!outputDone && monoSrcCount < maxSrcSamples && idleLoops < 120) {
        if (!inputDone) {
          val inIdx = decoder.dequeueInputBuffer(8_000)
          if (inIdx >= 0) {
            val inBuf = decoder.getInputBuffer(inIdx)
            if (inBuf != null) {
              val read = extractor.readSampleData(inBuf, 0)
              if (read < 0) {
                decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputDone = true
              } else {
                decoder.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                extractor.advance()
              }
            }
          }
        }

        val outIdx = decoder.dequeueOutputBuffer(info, 8_000)
        if (outIdx >= 0) {
          idleLoops = 0
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            outputDone = true
          }
          val outBuf = decoder.getOutputBuffer(outIdx)
          if (outBuf != null && info.size > 0) {
            outBuf.position(info.offset)
            outBuf.limit(info.offset + info.size)
            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val frameCount = shortBuf.remaining() / srcChannels
            for (f in 0 until frameCount) {
              if (monoSrcCount >= maxSrcSamples) break
              var sum = 0
              for (c in 0 until srcChannels) {
                sum += shortBuf.get().toInt()
              }
              monoSrcList[monoSrcCount++] = (sum / srcChannels).toShort()
            }
          }
          decoder.releaseOutputBuffer(outIdx, false)
        } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
          idleLoops++
        }
      }

      if (monoSrcCount < 100) return null

      // Resample linearly to targetSampleRate if needed
      if (srcSampleRate == targetSampleRate) {
        monoSrcList.copyOf(monoSrcCount)
      } else {
        val ratio = srcSampleRate.toDouble() / targetSampleRate.toDouble()
        val outLen = (monoSrcCount / ratio).toInt().coerceAtLeast(1)
        val resampled = ShortArray(outLen)
        for (i in 0 until outLen) {
          val pos = i * ratio
          val idx0 = pos.toInt().coerceIn(0, monoSrcCount - 1)
          val idx1 = (idx0 + 1).coerceIn(0, monoSrcCount - 1)
          val frac = (pos - idx0).toFloat()
          val v = monoSrcList[idx0] * (1f - frac) + monoSrcList[idx1] * frac
          resampled[i] = v.toInt().coerceIn(-32768, 32767).toShort()
        }
        resampled
      }
    } catch (e: Exception) {
      Log.w(TAG, "Unable to decode custom music track: ${e.message}")
      null
    } finally {
      try { extractor?.release() } catch (_: Exception) {}
      try { decoder?.stop(); decoder?.release() } catch (_: Exception) {}
    }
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

  /**
   * Multiplexes mixed tool-specific ASMR + optional custom background music into an MP4 file.
   * Falls back safely to ASMR-only if the selected music track cannot be decoded.
   */
  fun mixAudioTracksToMp4(
    context: Context,
    videoOnlyFile: File,
    outputWithAudioFile: File,
    durationSeconds: Float,
    activeStartSec: Float,
    activeEndSec: Float,
    toolSegments: List<ToolAsmrSegment>,
    audioConfig: StudioAudioConfig,
    strokeFrames: List<StrokeAudioFrame> = emptyList(),
    videoFps: Int = 30,
    paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
    enableLoopAudioFade: Boolean = false,
    voiceAudioPath: String? = null,
    voiceVolume: Float = 1.0f
  ): MixResult {
    val hasCustomMusic = !audioConfig.customMusicUriString.isNullOrBlank()
    val wantAsmr = audioConfig.enableToolSpecificAsmr && audioConfig.asmrVolume > 0.01f
    val wantVoice = !voiceAudioPath.isNullOrBlank() && voiceVolume > 0.01f
    if (!wantAsmr && !hasCustomMusic && !wantVoice) {
      return MixResult(success = false, customMusicMixed = false)
    }

    var muxer: MediaMuxer? = null
    var extractor: MediaExtractor? = null
    var audioCodec: MediaCodec? = null
    var customMusicFailed = false
    var customMusicMixed = false

    try {
      extractor = MediaExtractor()
      extractor.setDataSource(videoOnlyFile.absolutePath)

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
        return MixResult(false, false)
      }
      extractor.selectTrack(videoTrackIndexInExtractor)

      val extractorDurationUs = if (videoFormat.containsKey(AndroidMediaFormat.KEY_DURATION)) {
        videoFormat.getLong(AndroidMediaFormat.KEY_DURATION)
      } else {
        (durationSeconds * 1_000_000).toLong()
      }
      val actualDurationSec = maxOf(durationSeconds, (extractorDurationUs / 1_000_000f) + 0.6f).coerceAtLeast(2.0f)
      val totalSamples = (actualDurationSec * SAMPLE_RATE).toInt().coerceAtLeast(SAMPLE_RATE)

      // 1. Optional Stroke-Synced + Paper-Texture-Aware ASMR PCM
      val asmrPcm = if (wantAsmr) {
        if (strokeFrames.isNotEmpty()) {
          generateStrokeSyncedAsmrPcm(
            durationSeconds = actualDurationSec,
            activeStartSec = activeStartSec.coerceIn(0f, actualDurationSec),
            activeEndSec = activeEndSec.coerceIn(activeStartSec, actualDurationSec),
            strokeFrames = strokeFrames,
            videoFps = videoFps,
            paperTexture = paperTexture,
            sampleRate = SAMPLE_RATE
          )
        } else {
          generateToolSpecificAsmrPcm(
            durationSeconds = actualDurationSec,
            activeStartSec = activeStartSec.coerceIn(0f, actualDurationSec),
            activeEndSec = activeEndSec.coerceIn(activeStartSec, actualDurationSec),
            toolSegments = toolSegments,
            sampleRate = SAMPLE_RATE
          )
        }
      } else null

      // 2. Optional Custom Background Music PCM (decoded on-device, zero external deps)
      val musicPcm = if (hasCustomMusic && audioConfig.musicVolume > 0.01f) {
        val decoded = decodeAudioUriToMonoPcm(
          context = context,
          uriString = audioConfig.customMusicUriString!!,
          targetSampleRate = SAMPLE_RATE,
          maxOutputSeconds = actualDurationSec
        )
        if (decoded == null) {
          customMusicFailed = true
        } else {
          customMusicMixed = true
        }
        decoded
      } else null

      // 2b. Optional Offline Recorded Voice Track (primary audio; ducks background music automatically)
      val voicePcm = if (wantVoice) {
        com.example.audio.VoiceRecorderEngine.readWavToMonoPcm(
          path = voiceAudioPath!!,
          targetSampleRate = SAMPLE_RATE
        ).takeIf { it.isNotEmpty() }
      } else null
      val duckEnvelope = if (voicePcm != null && musicPcm != null) {
        com.example.audio.VoiceRecorderEngine.computeMusicDuckingEnvelope(
          voicePcm = voicePcm,
          sampleRate = SAMPLE_RATE,
          duckedGain = 0.22f
        )
      } else null

      if (asmrPcm == null && musicPcm == null && voicePcm == null) {
        return MixResult(success = false, customMusicMixed = false, customMusicFailed = customMusicFailed)
      }

      // 3. Combine tracks with soft clipping protection + music ducking under voice + fade-out
      val pcmBytes = ByteArray(totalSamples * 2)
      val musicFadeSamples = (SAMPLE_RATE * (if (enableLoopAudioFade) 0.8f else 1.5f)).toInt().coerceAtLeast(1)
      val loopFadeInSamples = (SAMPLE_RATE * 0.25f).toInt().coerceAtLeast(1)
      val loopFadeOutSamples = (SAMPLE_RATE * 0.8f).toInt().coerceAtLeast(1)
      val asmrVol = audioConfig.asmrVolume.coerceIn(0f, 1f)
      val musicVol = audioConfig.musicVolume.coerceIn(0f, 1f)
      val resolvedVoiceVol = voiceVolume.coerceIn(0f, 1.4f)

      for (i in 0 until totalSamples) {
        var mixed = 0f
        if (asmrPcm != null && i < asmrPcm.size) {
          val asmrDuck = if (duckEnvelope != null && i < duckEnvelope.size) (0.55f + 0.45f * duckEnvelope[i]) else 1f
          mixed += asmrPcm[i] * asmrVol * asmrDuck
        }
        if (musicPcm != null && musicPcm.isNotEmpty()) {
          val mSample = musicPcm[i % musicPcm.size]
          val endFade = if ((audioConfig.enableMusicFadeOut || enableLoopAudioFade) && i > totalSamples - musicFadeSamples) {
            val u = ((totalSamples - i).toFloat() / musicFadeSamples).coerceIn(0f, 1f)
            0.5f - 0.5f * kotlin.math.cos(u * Math.PI).toFloat()
          } else 1f
          val startFade = if (enableLoopAudioFade && i < loopFadeInSamples) {
            val u = (i.toFloat() / loopFadeInSamples).coerceIn(0f, 1f)
            0.5f - 0.5f * kotlin.math.cos(u * Math.PI).toFloat()
          } else 1f
          val duckGain = if (duckEnvelope != null && i < duckEnvelope.size) duckEnvelope[i] else 1f
          mixed += mSample * musicVol * endFade * startFade * duckGain
        }
        if (voicePcm != null && i < voicePcm.size) {
          mixed += voicePcm[i] * 32767f * resolvedVoiceVol
        }
        if (enableLoopAudioFade) {
          val masterFade = when {
            i < loopFadeInSamples -> {
              val u = (i.toFloat() / loopFadeInSamples).coerceIn(0f, 1f)
              0.5f - 0.5f * kotlin.math.cos(u * Math.PI).toFloat()
            }
            i > totalSamples - loopFadeOutSamples -> {
              val u = ((totalSamples - i).toFloat() / loopFadeOutSamples).coerceIn(0f, 1f)
              0.5f - 0.5f * kotlin.math.cos(u * Math.PI).toFloat()
            }
            else -> 1f
          }
          mixed *= masterFade
        }
        val clamped = mixed.toInt().coerceIn(-32767, 32767).toShort()
        val bi = i * 2
        pcmBytes[bi] = (clamped.toInt() and 0xFF).toByte()
        pcmBytes[bi + 1] = ((clamped.toInt() shr 8) and 0xFF).toByte()
      }

      // 4. Encode mixed PCM to AAC LC (96 kbps)
      val mimeAudio = AndroidMediaFormat.MIMETYPE_AUDIO_AAC
      val audioFormat = AndroidMediaFormat.createAudioFormat(mimeAudio, SAMPLE_RATE, 1).apply {
        setInteger(AndroidMediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
        setInteger(AndroidMediaFormat.KEY_BIT_RATE, if (musicPcm != null || voicePcm != null) 96_000 else 64_000)
        setInteger(AndroidMediaFormat.KEY_MAX_INPUT_SIZE, 16384)
      }
      audioCodec = MediaCodec.createEncoderByType(mimeAudio)
      audioCodec.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      audioCodec.start()

      val aacPackets = mutableListOf<AacPacket>()
      var aacOutputFormat: AndroidMediaFormat? = null
      val bufferInfo = MediaCodec.BufferInfo()
      var pcmOffset = 0
      var isInputDone = false
      var isOutputDone = false

      while (!isOutputDone) {
        if (!isInputDone) {
          val inputIndex = audioCodec.dequeueInputBuffer(10_000)
          if (inputIndex >= 0) {
            val inputBuffer = audioCodec.getInputBuffer(inputIndex)
            if (inputBuffer != null) {
              inputBuffer.clear()
              val remaining = pcmBytes.size - pcmOffset
              if (remaining <= 0) {
                audioCodec.queueInputBuffer(inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                isInputDone = true
              } else {
                val chunkSize = remaining.coerceAtMost(4096)
                inputBuffer.put(pcmBytes, pcmOffset, chunkSize)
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
        return MixResult(false, false, customMusicFailed)
      }

      // 5. Interleaved Video + Audio MP4 Muxing
      muxer = MediaMuxer(outputWithAudioFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val muxVideoTrackIndex = muxer.addTrack(videoFormat)
      val muxAudioTrackIndex = muxer.addTrack(aacOutputFormat)
      muxer.start()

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

      return MixResult(success = true, customMusicMixed = customMusicMixed, customMusicFailed = customMusicFailed)
    } catch (e: Exception) {
      Log.e(TAG, "Error mixing audio into MP4: ${e.message}", e)
      return MixResult(false, false, customMusicFailed)
    } finally {
      try { extractor?.release() } catch (_: Exception) {}
      try { audioCodec?.stop(); audioCodec?.release() } catch (_: Exception) {}
      try { muxer?.stop(); muxer?.release() } catch (_: Exception) {}
    }
  }

  private fun AndroidMediaFormat.getInteger(key: String, defaultValue: Int): Int {
    return if (containsKey(key)) getInteger(key) else defaultValue
  }
}
