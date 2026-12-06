package ai.friday.assistant.voice.provider

import androidx.annotation.Keep
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.jvm.functions.Function1

/**
 * sherpa-onnx invokes Function1<FloatArray, Int> directly from JNI.
 * A named kept class preserves the concrete invoke(float[]): Integer method
 * that Android's desugared synthetic lambda did not expose.
 */
@Keep
internal class SherpaSynthesisCancellationCallback(
    private val cancelled: AtomicBoolean
) : Function1<FloatArray, Int> {
    @Keep
    override fun invoke(pcm: FloatArray): Int = if (cancelled.get()) 0 else 1
}
