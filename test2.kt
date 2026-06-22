import com.google.mediapipe.tasks.genai.llminference.LlmInference
import android.content.Context

fun test(context: Context) {
    val options = LlmInference.LlmInferenceOptions.builder()
        .setModelPath("path")
        .setMaxTokens(1024)
        .setResultListener { partialResult, done -> }
        .setErrorListener { error -> }
        .build()
    val engine = LlmInference.createFromOptions(context, options)
    engine.generateResponseAsync("test")
}
