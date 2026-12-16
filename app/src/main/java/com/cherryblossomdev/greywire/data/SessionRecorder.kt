package com.cherryblossomdev.greywire.data

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.SystemClock
import com.cherryblossomdev.greywire.network.AudioDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Recording a session in the app (roadmap 2.3), as the web's Sessions page and
// the Prosaurus app do. On a phone it's MediaRecorder writing AAC (.m4a), so a
// long practice fits under the upload limit (about 52 minutes at 256 kbps).
// On the emulator it's AudioRecord writing WAV, raised to the user's
// normalization peak: the emulator passes the host microphone through only on
// the MIC source, and at a few percent of full scale, as the Prosaurus app found.
// Either way recording stops by itself just under the upload limit.

/** A finished recording, ready for the upload form. */
data class Recording(val file: File, val fileName: String, val mimeType: String, val seconds: Int)

class SessionRecorder(private val context: Context, private val scope: CoroutineScope) {

    private val _seconds = MutableStateFlow(0)
    /** How long the current recording has run. */
    val seconds: StateFlow<Int> = _seconds

    private val _level = MutableStateFlow(0f)
    /** The input's recent peak, 0 to 1, for the level meter. */
    val level: StateFlow<Float> = _level

    private val _limitReached = MutableStateFlow(false)
    /** Recording stopped itself at the upload limit; [stop] still has to be called. */
    val limitReached: StateFlow<Boolean> = _limitReached

    private var mediaRecorder: MediaRecorder? = null
    private var audioRecord: AudioRecord? = null
    private val effects = mutableListOf<AudioEffect>()
    private var pollJob: Job? = null
    private var captureJob: Job? = null
    private var outputFile: File? = null
    private var pcmFile: File? = null
    private var normalization = DEFAULT_NORMALIZATION
    private var startedAt = 0L

    val isRecording: Boolean get() = mediaRecorder != null || audioRecord != null

    /** Starts recording into [dir]. Throws if the microphone can't be opened. */
    fun start(dir: File, defaults: AudioDefaults) {
        check(!isRecording) { "Already recording" }
        dir.mkdirs()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        _seconds.value = 0
        _level.value = 0f
        _limitReached.value = false
        normalization = (defaults.recordingNormalization ?: DEFAULT_NORMALIZATION).coerceIn(0.1f, 1f)
        if (isEmulator) startPcm(File(dir, "recording-$stamp.wav"), defaults) else startAac(File(dir, "recording-$stamp.m4a"), defaults)
        startedAt = SystemClock.elapsedRealtime()
        pollJob = scope.launch {
            while (isActive) {
                delay(LEVEL_POLL_MS)
                _seconds.value = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
                mediaRecorder?.let { recorder ->
                    _level.value = runCatching { recorder.maxAmplitude }.getOrDefault(0) / 32767f
                }
            }
        }
    }

    /** Stops and finishes the file. Null if nothing usable was recorded. */
    suspend fun stop(): Recording? {
        val seconds = ((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()
        pollJob?.cancel()
        pollJob = null
        _level.value = 0f
        val file = outputFile ?: return null
        outputFile = null
        val ok = when {
            mediaRecorder != null -> stopAac()
            audioRecord != null -> stopPcm(file)
            else -> false
        }
        releaseEffects()
        if (!ok || !file.exists() || file.length() == 0L) {
            file.delete()
            return null
        }
        val isWav = file.extension == "wav"
        return Recording(file, file.name, if (isWav) "audio/wav" else "audio/mp4", seconds)
    }

    /** Stops and throws the recording away. */
    fun cancel() {
        pollJob?.cancel()
        pollJob = null
        captureJob?.cancel()
        captureJob = null
        mediaRecorder?.let { recorder ->
            runCatching { recorder.stop() }
            recorder.release()
        }
        mediaRecorder = null
        audioRecord?.let { record ->
            runCatching { record.stop() }
            record.release()
        }
        audioRecord = null
        releaseEffects()
        outputFile?.delete()
        outputFile = null
        pcmFile?.delete()
        pcmFile = null
        _level.value = 0f
    }

    // ===== Phone: MediaRecorder, AAC in an MP4 container =====

    private fun startAac(file: File, defaults: AudioDefaults) {
        // The closest source to the user's settings, as in the Prosaurus app:
        // no processing at all suits instruments best
        val preferred = when {
            !defaults.echoCancellation && !defaults.noiseSuppression && !defaults.autoGainControl ->
                MediaRecorder.AudioSource.UNPROCESSED
            defaults.noiseSuppression && !defaults.echoCancellation && !defaults.autoGainControl ->
                MediaRecorder.AudioSource.VOICE_RECOGNITION
            else -> MediaRecorder.AudioSource.MIC
        }
        val bitrate = (defaults.bitrate ?: DEFAULT_BITRATE).coerceIn(64_000, 320_000)
        val recorder = try {
            buildAac(file, preferred, bitrate)
        } catch (e: Exception) {
            // Not every phone has UNPROCESSED or VOICE_RECOGNITION
            if (preferred == MediaRecorder.AudioSource.MIC) throw e
            buildAac(file, MediaRecorder.AudioSource.MIC, bitrate)
        }
        try {
            recorder.start()
        } catch (e: Exception) {
            recorder.release()
            file.delete()
            throw e
        }
        mediaRecorder = recorder
        outputFile = file
    }

    private fun buildAac(file: File, source: Int, bitrate: Int): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
        else @Suppress("DEPRECATION") MediaRecorder()
        try {
            recorder.setAudioSource(source)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioChannels(1)
            recorder.setAudioSamplingRate(SAMPLE_RATE)
            recorder.setAudioEncodingBitRate(bitrate)
            recorder.setOutputFile(file.absolutePath)
            recorder.setMaxFileSize(MAX_UPLOAD_BYTES)
            recorder.setOnInfoListener { _, what, _ ->
                // The recorder has already stopped itself; the file is complete
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED) _limitReached.value = true
            }
            recorder.prepare()
        } catch (e: Exception) {
            recorder.release()
            throw e
        }
        return recorder
    }

    private fun stopAac(): Boolean {
        val recorder = mediaRecorder ?: return false
        mediaRecorder = null
        // stop() throws if nothing was recorded (or after the size limit stopped it)
        val ok = runCatching { recorder.stop() }.isSuccess || _limitReached.value
        recorder.release()
        return ok
    }

    // ===== Emulator: AudioRecord, raw PCM, then WAV =====

    @SuppressLint("MissingPermission") // The screen asks for RECORD_AUDIO first
    private fun startPcm(file: File, defaults: AudioDefaults) {
        val bufferSize = maxOf(
            AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT),
            8192
        )
        val record = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufferSize)
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("Couldn't open the microphone")
        }
        val session = record.audioSessionId
        if (defaults.autoGainControl && AutomaticGainControl.isAvailable()) AutomaticGainControl.create(session)?.let { it.enabled = true; effects += it }
        if (defaults.noiseSuppression && NoiseSuppressor.isAvailable()) NoiseSuppressor.create(session)?.let { it.enabled = true; effects += it }
        if (defaults.echoCancellation && AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(session)?.let { it.enabled = true; effects += it }

        val pcm = File(file.parentFile, file.nameWithoutExtension + ".pcm")
        try {
            record.startRecording()
        } catch (e: Exception) {
            record.release()
            releaseEffects()
            throw e
        }
        audioRecord = record
        outputFile = file
        pcmFile = pcm
        // Written to a file as it comes, so a long recording doesn't fill memory
        captureJob = scope.launch(Dispatchers.IO) {
            val buffer = ShortArray(bufferSize / 2)
            val bytes = ByteBuffer.allocate(buffer.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            var written = 0L
            pcm.outputStream().buffered().use { out ->
                while (isActive && record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    bytes.clear()
                    var peak = 0
                    for (i in 0 until read) {
                        bytes.putShort(buffer[i])
                        peak = maxOf(peak, abs(buffer[i].toInt()))
                    }
                    out.write(bytes.array(), 0, read * 2)
                    written += read * 2
                    _level.value = peak / 32767f
                    if (written + WAV_HEADER_BYTES >= MAX_UPLOAD_BYTES) {
                        _limitReached.value = true
                        break
                    }
                }
            }
        }
    }

    private suspend fun stopPcm(file: File): Boolean {
        val record = audioRecord ?: return false
        audioRecord = null
        runCatching { record.stop() }
        captureJob?.join()
        captureJob = null
        record.release()
        val pcm = pcmFile ?: return false
        pcmFile = null
        return withContext(Dispatchers.IO) {
            try {
                writeWav(pcm, file)
                true
            } catch (e: Exception) {
                false
            } finally {
                pcm.delete()
            }
        }
    }

    /** Copies [pcm] into a WAV file, raising its peak to [normalization] (never lowering it). */
    private fun writeWav(pcm: File, wav: File) {
        var peak = 0
        val chunk = ByteArray(64 * 1024)
        pcm.inputStream().buffered().use { input ->
            while (true) {
                val n = input.read(chunk)
                if (n <= 0) break
                val shorts = ByteBuffer.wrap(chunk, 0, n).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                while (shorts.hasRemaining()) peak = maxOf(peak, abs(shorts.get().toInt()))
            }
        }
        val target = normalization * 32767f
        val gain = if (peak > 0 && peak < target) target / peak else 1f
        val dataSize = pcm.length()
        RandomAccessFile(wav, "rw").use { out ->
            out.setLength(0)
            out.write(wavHeader(dataSize))
            pcm.inputStream().buffered().use { input ->
                while (true) {
                    val n = input.read(chunk)
                    if (n <= 0) break
                    if (gain != 1f) {
                        val buffer = ByteBuffer.wrap(chunk, 0, n).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until n / 2) {
                            val scaled = (buffer.getShort(i * 2) * gain).roundToInt().coerceIn(-32768, 32767)
                            buffer.putShort(i * 2, scaled.toShort())
                        }
                    }
                    out.write(chunk, 0, n)
                }
            }
        }
    }

    private fun wavHeader(dataSize: Long): ByteArray {
        val header = ByteBuffer.allocate(WAV_HEADER_BYTES).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII)).putInt((36 + dataSize).toInt())
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII)).putInt(16)
        header.putShort(1).putShort(1) // PCM, mono
        header.putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2)
        header.putShort(2).putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII)).putInt(dataSize.toInt())
        return header.array()
    }

    private fun releaseEffects() {
        effects.forEach { it.release() }
        effects.clear()
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val DEFAULT_BITRATE = 256_000
        private const val DEFAULT_NORMALIZATION = 0.9f
        private const val WAV_HEADER_BYTES = 44
        private const val LEVEL_POLL_MS = 80L

        /** The Android emulator, which needs the WAV path (see the top of this file). */
        val isEmulator: Boolean by lazy {
            Build.FINGERPRINT.startsWith("generic") ||
                Build.FINGERPRINT.startsWith("unknown") ||
                Build.FINGERPRINT.contains("sdk_gphone") ||
                Build.MODEL.startsWith("sdk_gphone") ||
                Build.MODEL.contains("google_sdk", ignoreCase = true) ||
                Build.MODEL.contains("Emulator", ignoreCase = true) ||
                Build.MODEL.contains("Android SDK built for", ignoreCase = true) ||
                Build.DEVICE.startsWith("emu") ||
                (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
        }
    }
}
