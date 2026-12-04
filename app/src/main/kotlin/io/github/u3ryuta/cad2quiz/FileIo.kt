package io.github.u3ryuta.cad2quiz

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val MAX_BYTES = 5 * 1024 * 1024

suspend fun readText(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val stream = context.contentResolver.openInputStream(uri) ?: error("開けません")
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_BYTES) error("ファイルが大きすぎます")
                out.write(buffer, 0, n)
            }
            String(out.toByteArray(), Charsets.UTF_8)
        }
    }
}

suspend fun writeText(context: Context, uri: Uri, text: String): Result<Unit> = withContext(Dispatchers.IO) {
    runCatching {
        val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("開けません")
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }
}
