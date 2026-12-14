package com.shamel.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MimeTypes
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Reads a subtitle file picked by the user and saves it as UTF-8, so Arabic letters show correctly. */
fun importSubtitle(ctx: Context, u: Uri): Pair<Uri, String>? {
    val bytes = ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } ?: return null
    if (bytes.isEmpty() || bytes.size > 5_000_000) return null
    val text = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: Exception) {
        // Old Arabic subtitle files are usually Windows-1256, not UTF-8.
        String(bytes, charset("windows-1256"))
    }
    val clean = text.removePrefix("\uFEFF")
    val kind = when {
        clean.trimStart().startsWith("WEBVTT") -> "vtt"
        clean.contains("[Script Info]") -> "ass"
        else -> "srt"
    }
    val f = File(ctx.cacheDir, "subtitle.$kind")
    f.writeText(clean)
    val mime = when (kind) {
        "vtt" -> MimeTypes.TEXT_VTT
        "ass" -> MimeTypes.TEXT_SSA
        else -> MimeTypes.APPLICATION_SUBRIP
    }
    return Uri.fromFile(f) to mime
}
