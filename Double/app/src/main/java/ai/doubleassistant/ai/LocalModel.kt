package ai.doubleassistant.ai
import android.content.Context
import java.io.File
object LocalModel {
 const val FILE_NAME = "gemma-4-E2B-it.litertlm"
 const val MODEL_URL = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm?download=true"
 fun file(context: Context): File = File(context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), FILE_NAME)
 fun isInstalled(context: Context): Boolean = file(context).let { it.exists() && it.length() > 1_000_000_000L }
}
