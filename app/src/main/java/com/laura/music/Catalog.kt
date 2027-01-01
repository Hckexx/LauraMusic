package com.laura.music

import android.content.Context
import android.graphics.*
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Fictional albums with generated audio and artwork. Replace with a real MusicProvider later. */
class DemoCatalog(private val context: Context) : MusicProvider {
    private class Release(val album: String, val artist: String, val from: Long, val to: Long, val songs: List<String>)

    private val releases = listOf(
        Release("Afterglow", "Nova Reyes", 0xFFA78BFA, 0xFF35205E, listOf("Violet Hour", "Soft Static", "Last Train Home")),
        Release("Midnight Transit", "Kaito Vale", 0xFF2DD4BF, 0xFF10233F, listOf("Neon Rain", "Platform Nine", "Signal")),
        Release("Lime Season", "Mira Sol", 0xFFB7F36B, 0xFF14532D, listOf("Green Light", "Citrus Sky", "Paper Planes")),
        Release("Deep Current", "The Low Tides", 0xFFFB7185, 0xFF3B1026, listOf("Undertow", "Salt & Glass", "Harbour"))
    )

    override fun tracks(): List<Track> = releases.flatMapIndexed { a, r ->
        val cover = cover(r)
        r.songs.mapIndexed { i, song -> Track(Uri.fromFile(audio(a * 3 + i)), song, r.artist, cover, r.album) }
    }

    private fun cover(r: Release): File {
        val file = File(context.filesDir, "cover_${r.album.hashCode()}.jpg")
        if (file.exists()) return file
        val bitmap = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 512f, 512f, r.from.toInt(), r.to.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        paint.color = 0x26FFFFFF
        val shift = (r.album.length * 17 % 160).toFloat()
        canvas.drawCircle(150f + shift, 190f, 170f, paint)
        canvas.drawCircle(390f - shift, 350f, 110f, paint)
        paint.color = -1
        paint.textSize = 44f
        paint.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(r.album, 32f, 470f, paint)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        return file
    }

    private fun audio(n: Int): File {
        val file = File(context.filesDir, "song_$n.wav")
        if (file.exists()) return file
        val rate = 8000
        val count = rate * 20
        val root = 196.0 * 2.0.pow((n * 5 % 12) / 12.0)
        val notes = doubleArrayOf(1.0, 1.25, 1.5, 2.0)
        val b = ByteBuffer.allocate(44 + count * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + count * 2).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(count * 2)
        val beat = rate / 4 + n * 80
        repeat(count) {
            val f = root * notes[(it / beat) % notes.size]
            val fade = 1.0 - (it % beat).toDouble() / beat
            b.putShort((7000 * fade * sin(2 * PI * f * it / rate)).toInt().toShort())
        }
        file.writeBytes(b.array())
        return file
    }
}
