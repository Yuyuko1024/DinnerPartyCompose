package cc.dinnerparty.compose.data.journey

import android.content.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import cc.dinnerparty.compose.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

internal fun Context.copyPost(text: String) {
    val clipboard = requireNotNull(getSystemService(ClipboardManager::class.java))
    clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.share_post), text))
}

internal suspend fun Context.savePost(uri: Uri, text: String) = withContext(Dispatchers.IO) {
    val stream = contentResolver.openOutputStream(uri) ?: throw IOException("Document unavailable")
    stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
}

internal suspend fun Context.saveCards(images: List<ShareImage>, tree: Uri?) = withContext(Dispatchers.IO) {
    val stamp = System.currentTimeMillis()
    val resolver = contentResolver
    val created = mutableListOf<Uri>()
    try {
        images.forEachIndexed { index, image ->
            val name = "DinnerParty_${stamp}_${(index + 1).toString().padStart(2, '0')}.png"
            val output = if (Build.VERSION.SDK_INT >= 29) {
                val fields = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DinnerParty")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, fields)
            } else {
                val directory = requireNotNull(tree)
                val parent = DocumentsContract.buildDocumentUriUsingTree(directory, DocumentsContract.getTreeDocumentId(directory))
                DocumentsContract.createDocument(resolver, parent, "image/png", name)
            } ?: throw IOException("Cannot create image")
            created.add(output)
            val stream = resolver.openOutputStream(output) ?: throw IOException("Cannot open image")
            stream.use { sink -> image.file.inputStream().use { it.copyTo(sink) } }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            created.forEach { check(resolver.update(it, ready, null, null) == 1) }
        }
    } catch (error: Exception) {
        created.forEach { uri ->
            if (Build.VERSION.SDK_INT >= 29) resolver.delete(uri, null, null)
            else DocumentsContract.deleteDocument(resolver, uri)
        }
        throw error
    }
}

internal suspend fun Context.shareCards(images: List<ShareImage>, text: String, title: String) {
    val files = withContext(Dispatchers.IO) {
        val folder = File(cacheDir, "diary-export")
        folder.mkdirs()
        val cutoff = System.currentTimeMillis() - 86_400_000L
        folder.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
        val prefix = UUID.randomUUID()
        images.mapIndexedTo(ArrayList<Uri>()) { index, image ->
            val copy = image.file.copyTo(File(folder, "${prefix}_${index + 1}.png"))
            FileProvider.getUriForFile(this@shareCards, "$packageName.fileprovider", copy)
        }
    }
    val send = Intent(if (files.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_SUBJECT, title)
        if (files.size == 1) putExtra(Intent.EXTRA_STREAM, files.first())
        else putParcelableArrayListExtra(Intent.EXTRA_STREAM, files)
        clipData = ClipData.newUri(contentResolver, title, files.first()).apply {
            files.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    copyPost(text)
    startActivity(Intent.createChooser(send, getString(R.string.share_system)))
}
