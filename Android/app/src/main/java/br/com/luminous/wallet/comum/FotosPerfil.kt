package br.com.luminous.wallet.comum

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

object FotosPerfil {
    private const val LADO_MAXIMO = 512
    private val nomeValido = Regex("[0-9a-f-]{36}\\.jpg")

    fun rascunho(context: Context, id: String) = File(context.cacheDir, "avatar-$id.jpg")

    fun foto(context: Context, nome: String?): File? = nome?.takeIf(nomeValido::matches)
        ?.let { File(File(context.noBackupFilesDir, "fotos-perfil"), it) }

    fun preparar(context: Context, uri: Uri, destino: File) {
        val imagem = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val (largura, altura) = dimensoes(info.size.width, info.size.height)
                decoder.setTargetSize(largura, altura)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else decodificarLegado(context, uri)
        val arquivo = AtomicFile(destino)
        try {
            val saida = arquivo.startWrite()
            try {
                check(imagem.compress(Bitmap.CompressFormat.JPEG, 88, saida)) { "Não foi possível salvar a imagem." }
                arquivo.finishWrite(saida)
            } catch (erro: Exception) {
                arquivo.failWrite(saida)
                throw erro
            }
        } finally { imagem.recycle() }
    }

    fun persistir(context: Context, rascunho: File): String {
        val nome = "${UUID.randomUUID()}.jpg"
        val destino = requireNotNull(foto(context, nome))
        check(destino.parentFile!!.isDirectory || destino.parentFile!!.mkdirs())
        try { rascunho.copyTo(destino) }
        catch (erro: Exception) { destino.delete(); throw erro }
        return nome
    }

    fun importarCompartilhada(context: Context, bytes: ByteArray): String {
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opcoes)
        val (largura, altura) = dimensoes(opcoes.outWidth, opcoes.outHeight)
        opcoes.inSampleSize = Integer.highestOneBit(maxOf(1, maxOf(opcoes.outWidth, opcoes.outHeight) / LADO_MAXIMO))
        opcoes.inJustDecodeBounds = false
        val original = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opcoes))
        val reduzida = Bitmap.createScaledBitmap(original, largura, altura, true)
        val temporaria = File.createTempFile("perfil-compartilhado-", ".jpg", context.cacheDir)
        try {
            temporaria.outputStream().use { check(reduzida.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
            return persistir(context, temporaria)
        } finally {
            temporaria.delete()
            if (reduzida !== original) reduzida.recycle()
            original.recycle()
        }
    }

    private fun decodificarLegado(context: Context, uri: Uri): Bitmap {
        val resolver = context.contentResolver
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) }
        val (largura, altura) = dimensoes(opcoes.outWidth, opcoes.outHeight)
        opcoes.inSampleSize = Integer.highestOneBit(maxOf(1, maxOf(opcoes.outWidth, opcoes.outHeight) / LADO_MAXIMO))
        opcoes.inJustDecodeBounds = false
        val bitmap = requireNotNull(resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) })
        val reduzida = Bitmap.createScaledBitmap(bitmap, largura, altura, true)
        if (reduzida !== bitmap) bitmap.recycle()
        val orientacao = resolver.openInputStream(uri)?.use {
            try { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            catch (_: java.io.IOException) { ExifInterface.ORIENTATION_NORMAL }
        }
        val rotacao = when (orientacao) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return reduzida
        }
        return Bitmap.createBitmap(reduzida, 0, 0, reduzida.width, reduzida.height,
            Matrix().apply { postRotate(rotacao) }, true).also { if (it !== reduzida) reduzida.recycle() }
    }

    private fun dimensoes(largura: Int, altura: Int): Pair<Int, Int> {
        require(largura > 0 && altura > 0) { "Selecione uma imagem válida." }
        val escala = minOf(1.0, LADO_MAXIMO.toDouble() / maxOf(largura, altura))
        return (largura * escala).roundToInt().coerceAtLeast(1) to (altura * escala).roundToInt().coerceAtLeast(1)
    }
}
