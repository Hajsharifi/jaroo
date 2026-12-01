package ir.jaroo.search

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Turns the first seconds of any audio file into a small PCM WAV that the
 * embedding model can read. Decoding through MediaCodec means MP3, M4A, FLAC
 * and friends all work without shipping another codec.
 */
object AudioSampler {

    const val MAX_SECONDS = 20
    private const val TIMEOUT_US = 10_000L

    fun sampleWav(path: String, maxSeconds: Int = MAX_SECONDS): ByteArray? = runCatching {
        val file = File(path)
        if (!file.isFile || file.length() == 0L) return null

        val extractor = MediaExtractor()
        extractor.setDataSource(path)
        try {
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(i)
                val mime = candidate.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = candidate
                    break
                }
            }
            if (trackIndex < 0 || format == null) return null

            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else {
                android.media.AudioFormat.ENCODING_PCM_16BIT
            }

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val pcm = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var limitBytes = sampleRate * channels * 2 * maxSeconds

            try {
                while (!outputDone) {
                    if (!inputDone) {
                        val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (inIndex >= 0) {
                            val buffer = codec.getInputBuffer(inIndex) ?: continue
                            buffer.clear()
                            val size = extractor.readSampleData(buffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(
                                    inIndex, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(
                                    inIndex, 0, size, extractor.sampleTime, 0
                                )
                                extractor.advance()
                            }
                        }
                    }

                    when (val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)) {
                        MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFormat = codec.outputFormat
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                            limitBytes = sampleRate * channels * 2 * maxSeconds
                        }

                        else -> if (outIndex >= 0) {
                            val buffer = codec.getOutputBuffer(outIndex)
                            if (buffer != null && info.size > 0) {
                                buffer.position(info.offset)
                                buffer.limit(info.offset + info.size)
                                val chunk = ByteArray(info.size)
                                buffer.get(chunk)
                                pcm.write(
                                    if (pcmEncoding == android.media.AudioFormat.ENCODING_PCM_FLOAT) {
                                        floatToPcm16(chunk)
                                    } else {
                                        chunk
                                    }
                                )
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                            if (pcm.size() >= limitBytes) outputDone = true
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }

            val samples = pcm.toByteArray()
            if (samples.size < 2048) return null
            wav(samples, sampleRate, channels)
        } finally {
            runCatching { extractor.release() }
        }
    }.getOrNull()

    private fun floatToPcm16(bytes: ByteArray): ByteArray {
        val floats = ByteArray(bytes.size)
        val buffer = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        var out = 0
        while (buffer.remaining() >= 4 && out + 1 < floats.size) {
            val value = (buffer.float * 32767f).toInt().coerceIn(-32768, 32767)
            floats[out] = (value and 0xFF).toByte()
            floats[out + 1] = ((value shr 8) and 0xFF).toByte()
            out += 2
        }
        return floats.copyOf(out)
    }

    private fun wav(pcm: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val dataSize = pcm.size - (pcm.size % (channels * 2).coerceAtLeast(2))
        val out = ByteArrayOutputStream(44 + dataSize)
        val byteRate = sampleRate * channels * 2
        fun writeInt(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
            out.write((value shr 16) and 0xFF)
            out.write((value shr 24) and 0xFF)
        }
        fun writeShort(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
        }

        out.write("RIFF".toByteArray())
        writeInt(36 + dataSize)
        out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray())
        writeInt(16)
        writeShort(1)
        writeShort(channels)
        writeInt(sampleRate)
        writeInt(byteRate)
        writeShort(channels * 2)
        writeShort(16)
        out.write("data".toByteArray())
        writeInt(dataSize)
        out.write(pcm, 0, dataSize)
        return out.toByteArray()
    }
}
