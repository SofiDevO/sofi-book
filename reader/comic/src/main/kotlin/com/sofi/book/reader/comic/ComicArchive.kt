package com.sofi.book.reader.comic

import com.github.junrar.Archive
import com.sofi.book.core.model.MediaType
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile

/**
 * Acceso de solo lectura a las páginas de un cómic.
 *
 * CBZ es un ZIP, CB7 un archivo 7z y CBR un RAR. Se abre el contenedor de
 * forma aleatoria y se extrae una página cada vez, en lugar de descomprimir
 * el cómic entero en memoria.
 */
interface ComicArchive : Closeable {
    val pageNames: List<String>

    fun openPage(index: Int): InputStream
}

object ComicArchives {

    /**
     * BookOrbit clasifica el contenedor por extensión y no siempre acierta:
     * hay CBR que en realidad son ZIP (p. ej. varios números de Spawn).
     * Se decide por la cabecera del archivo y solo se confía en [format] si
     * la firma no reconoce ningún contenedor.
     */
    fun open(file: File, format: MediaType): ComicArchive = when (detect(file) ?: format) {
        MediaType.CBZ -> ZipComicArchive(file)
        MediaType.CB7 -> SevenZComicArchive(file)
        MediaType.CBR -> RarComicArchive(file)
        else -> error(
            com.sofi.book.core.common.AppMessages.text(
                "Formato de cómic no soportado: $format",
                "Unsupported comic format: $format",
            ),
        )
    }

    private fun detect(file: File): MediaType? = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(8)
            var read = 0
            while (read < header.size) {
                val count = input.read(header, read, header.size - read)
                if (count < 0) break
                read += count
            }
            when {
                read >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() -> MediaType.CBZ
                read >= 7 && header[0] == 0x52.toByte() && header[1] == 0x61.toByte() &&
                    header[2] == 0x72.toByte() && header[3] == 0x21.toByte() &&
                    header[4] == 0x1A.toByte() && header[5] == 0x07.toByte() -> MediaType.CBR
                read >= 6 && header[0] == 0x37.toByte() && header[1] == 0x7A.toByte() &&
                    header[2] == 0xBC.toByte() && header[3] == 0xAF.toByte() &&
                    header[4] == 0x27.toByte() && header[5] == 0x1C.toByte() -> MediaType.CB7
                else -> null
            }
        }
    }.getOrNull()
}

private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif")

internal fun isComicPage(name: String): Boolean {
    if (name.startsWith("__MACOSX")) return false
    if (name.endsWith("/")) return false
    return name.substringAfterLast('.', "").lowercase() in imageExtensions
}

internal fun naturalSort(names: List<String>): List<String> = names.sortedWith { a, b ->
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        val ca = a[i]
        val cb = b[j]
        if (ca.isDigit() && cb.isDigit()) {
            val startA = i
            val startB = j
            while (i < a.length && a[i].isDigit()) i++
            while (j < b.length && b[j].isDigit()) j++
            val numberA = a.substring(startA, i).toLongOrNull() ?: 0L
            val numberB = b.substring(startB, j).toLongOrNull() ?: 0L
            if (numberA != numberB) return@sortedWith numberA.compareTo(numberB)
        } else {
            if (ca.lowercaseChar() != cb.lowercaseChar()) {
                return@sortedWith ca.lowercaseChar().compareTo(cb.lowercaseChar())
            }
            i++
            j++
        }
    }
    a.length.compareTo(b.length)
}

private class ZipComicArchive(file: File) : ComicArchive {
    private val zip = ZipFile(file)
    private val entries = java.util.Collections.list(zip.entries())
        .filter { !it.isDirectory && isComicPage(it.name) }

    override val pageNames: List<String> = naturalSort(entries.map { it.name })

    private val byName = entries.associateBy { it.name }

    override fun openPage(index: Int): InputStream =
        zip.getInputStream(byName.getValue(pageNames[index]))

    override fun close() = zip.close()
}

private class SevenZComicArchive(file: File) : ComicArchive {
    private val sevenZ = SevenZFile(file)
    private val entries: List<SevenZArchiveEntry> = sevenZ.entries
        .filter { !it.isDirectory && isComicPage(it.name) }

    override val pageNames: List<String> = naturalSort(entries.map { it.name })

    private val byName = entries.associateBy { it.name }

    @Synchronized
    override fun openPage(index: Int): InputStream =
        sevenZ.getInputStream(byName.getValue(pageNames[index]))

    override fun close() = sevenZ.close()
}

private class RarComicArchive(file: File) : ComicArchive {
    private val archive = Archive(file)
    private val entries = archive.fileHeaders
        .filter { !it.isDirectory && isComicPage(it.fileName) }

    override val pageNames: List<String> = naturalSort(entries.map { it.fileName })

    private val byName = entries.associateBy { it.fileName }

    @Synchronized
    override fun openPage(index: Int): InputStream =
        archive.getInputStream(byName.getValue(pageNames[index]))

    override fun close() = archive.close()
}
