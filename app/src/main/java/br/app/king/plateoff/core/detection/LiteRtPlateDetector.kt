package br.app.king.plateoff.core.detection

import android.content.Context
import android.graphics.Bitmap
import br.app.king.plateoff.core.geometry.Letterbox
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Detector local com LiteRT. Contrato do modelo (ml/README.md):
 * entrada float32 [1, S, S, 3] RGB 0–255 em letterbox (fundo 114); saída float32 [1, N, 5] = cx, cy, w, h, score.
 * Nada sai do aparelho.
 */
class LiteRtPlateDetector(
    model: ByteBuffer,
    private val config: DetectorConfig,
    threads: Int = 4,
    useXnnpack: Boolean = true,
) : PlateDetector {

    private val interpreter = Interpreter(model, Interpreter.Options().setNumThreads(threads).setUseXNNPACK(useXnnpack))
    // Lock simples (não suspende): close() pode chegar enquanto uma inferência nativa ainda roda.
    private val lock = Any()
    private var closed = false
    override val inputSize: Int
    private val outputCount: Int

    init {
        val input = interpreter.getInputTensor(0).shape()
        require(input.size == 4 && input[0] == 1 && input[1] == input[2] && input[3] == 3) {
            "entrada inesperada: ${input.contentToString()}"
        }
        val output = interpreter.getOutputTensor(0).shape()
        require(output.size == 3 && output[0] == 1 && output[2] == DetectionPostprocess.FIELDS) {
            "saída inesperada: ${output.contentToString()}"
        }
        inputSize = input[1]
        outputCount = output[1]
    }

    private val inputBuffer = ByteBuffer.allocateDirect(4 * inputSize * inputSize * 3).order(ByteOrder.nativeOrder())
    private val outputBuffer = ByteBuffer.allocateDirect(4 * outputCount * DetectionPostprocess.FIELDS).order(ByteOrder.nativeOrder())
    private val inputFloats = FloatArray(inputSize * inputSize * 3)

    override suspend fun detect(image: Bitmap): DetectionResult = synchronized(lock) {
        if (closed) return DetectionResult.Failure(IllegalStateException("detector fechado"))
        try {
            val letterbox = Letterbox.compute(image.width, image.height, inputSize)
            fillInput(image, letterbox)
            outputBuffer.rewind()
            interpreter.run(inputBuffer, outputBuffer)
            outputBuffer.rewind()
            val raw = FloatArray(outputCount * DetectionPostprocess.FIELDS)
            outputBuffer.asFloatBuffer().get(raw)
            // Decodifica abaixo do limiar para achar "possíveis placas"; só as acima do limiar viram máscara.
            val all = DetectionPostprocess.decode(raw, letterbox, config.confThreshold * DetectionReview.SUSPECT_FACTOR, config.nmsIou)
            val (plates, below) = all.partition { it.confidence >= config.confThreshold }
            DetectionResult.Success(plates, DetectionReview.freeSuspects(plates, below))
        } catch (e: Exception) {
            DetectionResult.Failure(e)
        }
    }

    /** Letterbox igual ao do treino (ver [LetterboxResampler]) e cópia para o tensor de entrada. */
    private fun fillInput(image: Bitmap, lb: Letterbox) {
        val src = if (image.config == Bitmap.Config.HARDWARE) image.copy(Bitmap.Config.ARGB_8888, false) else image
        val pixels = IntArray(src.width * src.height)
        src.getPixels(pixels, 0, src.width, 0, 0, src.width, src.height)
        if (src !== image) src.recycle()
        LetterboxResampler.fill(pixels, image.width, image.height, lb, inputFloats)
        inputBuffer.rewind()
        inputBuffer.asFloatBuffer().put(inputFloats)
        inputBuffer.rewind()
    }

    override fun close() = synchronized(lock) {
        if (closed) return
        closed = true
        interpreter.close()
    }

    companion object {
        const val MODEL_ASSET = "models/plate_detector.tflite"
        const val CONFIG_ASSET = "models/plate_detector.json"

        /** Mapeia o modelo direto dos assets (exige noCompress "tflite" no Gradle). */
        @Throws(IOException::class)
        fun mapAsset(context: Context, path: String): MappedByteBuffer =
            context.assets.openFd(path).use { fd ->
                FileInputStream(fd.fileDescriptor).channel.use { ch ->
                    ch.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }

        fun readAssetText(context: Context, path: String): String? =
            runCatching { context.assets.open(path).bufferedReader().use { it.readText() } }.getOrNull()
    }
}
