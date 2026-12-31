package com.daniel.bloqueiachamadas

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

// Serve o APK baixado via content:// para o instalador do Android.
// Uri.fromFile (file://) com targetSdk >= 24 lanca FileUriExposedException
// e derrubava o app ao abrir a instalacao da atualizacao.
class ArquivosProvider : ContentProvider() {
    private fun arquivo(uri: Uri): File {
        val nome = uri.lastPathSegment ?: throw FileNotFoundException("sem nome")
        if (nome != "atualizacao.apk") throw FileNotFoundException(nome)
        val ctx = context ?: throw FileNotFoundException("sem contexto")
        return File(ctx.cacheDir, nome)
    }

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = arquivo(uri)
        if (!f.exists()) throw FileNotFoundException(f.path)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/vnd.android.package-archive"

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?
    ): Cursor {
        val f = arquivo(uri)
        val colunas = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(colunas)
        cursor.addRow(colunas.map { coluna ->
            when (coluna) {
                OpenableColumns.DISPLAY_NAME -> f.name
                OpenableColumns.SIZE -> if (f.exists()) f.length() else 0L
                else -> null
            }
        }.toTypedArray())
        return cursor
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
