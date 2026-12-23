package cc.dinnerparty.compose.ui.view.screen

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.data.journey.*
import cc.dinnerparty.compose.ui.viewmodel.JourneyShareViewModel
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.SaltTheme

@Composable
internal fun ShareDelivery(vm: JourneyShareViewModel, title: String) {
    val context = LocalContext.current
    val draft = vm.draft
    val images = vm.images
    val text = draft.exportText(stringResource(R.string.share_label))
    val textReady = !vm.busy && draft.text.isNotBlank()
    val ready = !vm.busy && images.isNotEmpty() && !vm.rendering
    var preview by remember { mutableStateOf(false) }
    var copied by remember(text) { mutableStateOf(false) }
    var saved by remember(images) { mutableStateOf(false) }
    fun tip(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun save(directory: Uri?) {
        if (!ready) return
        vm.perform {
            context.saveCards(images, directory)
            saved = true
            tip(context.getString(R.string.share_saved, images.size))
        }
    }
    val folder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) save(uri)
    }
    val document = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null && textReady) vm.perform {
            context.savePost(uri, text)
            tip(context.getString(R.string.share_text_saved))
        }
    }
    ReviewCard {
        ShareLabel(R.string.share_deliver)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ExportStep(1, R.string.share_preview) }
            OutlineAction(stringResource(R.string.share_all), ready) { preview = true }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ExportStep(2, R.string.share_copy) }
            OutlineAction(stringResource(if (copied) R.string.share_copied else R.string.share_copy_post), textReady) {
                vm.perform {
                    context.copyPost(text)
                    copied = true
                    tip(context.getString(R.string.share_copied))
                }
            }
        }
        ExportStep(3, R.string.share_export)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlineAction(stringResource(if (saved) R.string.share_saved else R.string.share_save, images.size), ready) {
                if (Build.VERSION.SDK_INT >= 29) save(null) else folder.launch(null)
            }
            OutlineAction(stringResource(R.string.share_system), ready && textReady) {
                vm.perform {
                    context.shareCards(images, text, title)
                    copied = true
                }
            }
        }
        ExportStep(4, R.string.share_publish)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            JourneyTextAction(stringResource(R.string.share_save_text), textReady) {
                document.launch(context.getString(R.string.share_file))
            }
        }
    }
    if (preview && images.isNotEmpty()) SharePreview(images, 0, text) { preview = false }
}

@Composable
private fun ExportStep(number: Int, label: Int) {
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$number.", color = SaltTheme.colors.highlight, fontWeight = FontWeight.SemiBold)
        Text(stringResource(label), color = SaltTheme.colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SharePreview(images: List<ShareImage>, start: Int, text: String?, close: () -> Unit) {
    val pager = rememberPagerState(initialPage = start) { images.size }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(SaltTheme.colors.background).systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally) {
            JourneyHeader(stringResource(R.string.share_preview), close, "${pager.currentPage + 1} / ${images.size}")
            Column(Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().aspectRatio(0.75f)) { index ->
                    AsyncImage(images[index].file, stringResource(R.string.share_photo, index + 1), Modifier.fillMaxSize())
                }
                if (text != null) Text(text, Modifier.padding(vertical = 16.dp), color = SaltTheme.colors.text,
                    fontSize = 16.sp, lineHeight = 26.sp)
            }
        }
    }
}
