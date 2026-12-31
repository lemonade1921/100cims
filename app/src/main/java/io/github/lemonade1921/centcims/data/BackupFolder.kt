package io.github.lemonade1921.centcims.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.IOException

private const val FILE_NAME = "100cims-copia.json"

/** The automatic backup: one file, in the export format, inside a folder picked by the user. */
class BackupFolder(private val resolver: ContentResolver, private val tree: Uri) {
    private val root = DocumentsContract.getTreeDocumentId(tree)

    /** The text of the backup, or null when the folder has none. */
    fun read(): String? {
        val file = find() ?: return null
        val input = resolver.openInputStream(file) ?: throw IOException("No stream")
        return input.use { it.readBytes() }.decodeToString()
    }

    fun write(text: String) {
        val file = find()
            ?: DocumentsContract.createDocument(
                resolver, DocumentsContract.buildDocumentUriUsingTree(tree, root), "application/json", FILE_NAME,
            )
            ?: throw IOException("Could not create the backup")
        val out = resolver.openOutputStream(file, "wt") ?: throw IOException("No stream")
        out.use { it.write(text.toByteArray()) }
    }

    private fun find(): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, root)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)
        val cursor = resolver.query(children, columns, null, null, null) ?: throw IOException("Folder not available")
        return cursor.use {
            while (it.moveToNext()) {
                if (it.getString(1) == FILE_NAME) {
                    return@use DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0))
                }
            }
            null
        }
    }
}

/** The name of the folder as the user knows it. */
fun folderName(tree: Uri): String =
    DocumentsContract.getTreeDocumentId(tree).substringAfterLast('/').substringAfterLast(':').ifEmpty { "/" }
