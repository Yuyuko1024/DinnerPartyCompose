@file:OptIn(UnstableSaltUiApi::class)

package cc.dinnerparty.compose.ui.view.content

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import cc.dinnerparty.compose.utils.rememberPermissionLauncher
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi
import kotlinx.coroutines.launch
import java.io.File

@Composable
internal fun CheckInDialog(placeId: Long, name: String, close: () -> Unit, onSuccess: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val form = remember { CheckInForm(context, placeId, lifecycle) }
    val scope = rememberCoroutineScope()
    val permission = rememberPermissionLauncher(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) { scope.launch { form.permissionResult(onSuccess) } }
    OverlayDialog(visible = true, onDismissRequest = close.takeIf { form.closable }) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.check_in_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(horizontal = 44.dp),
                )
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.place_card_close),
                    modifier = Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape)
                        .background(SaltTheme.colors.stroke.copy(alpha = 0.25f))
                        .clickable(enabled = form.closable, onClick = close).padding(10.dp),
                )
            }
            Text(text = name, fontWeight = FontWeight.SemiBold)
            val receipt = form.receipt
            if (receipt == null) {
                CheckInFields(form)
                CheckInPhotos(form)
            } else {
                Text(text = stringResource(R.string.check_in_success))
                if (!receipt.reviews.isNullOrEmpty()) {
                    Text(text = stringResource(R.string.check_in_review), color = SaltTheme.colors.subText)
                }
            }
            form.error?.let { Text(text = it, color = dinnerPartySemanticColors().belowAverage) }
            val label = when {
                form.step == CheckInStep.Locating -> R.string.check_in_locating
                form.step == CheckInStep.Sending -> R.string.comment_submitting
                form.done -> R.string.check_in_done
                receipt != null -> R.string.check_in_retry
                else -> R.string.place_action_check_in
            }
            Text(
                text = stringResource(label),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.fillMaxWidth().clip(CircleShape)
                    .background(SaltTheme.colors.highlight.copy(alpha = if (form.idle) 1f else 0.55f))
                    .clickable(enabled = form.idle) {
                        if (form.done) close() else scope.launch { form.submit(permission, onSuccess) }
                    }.padding(14.dp),
            )
        }
    }
}

@Composable
private fun CheckInFields(form: CheckInForm) {
    val draft = form.draft
    Text(text = stringResource(R.string.check_in_distance), color = SaltTheme.colors.subText)
    Text(text = stringResource(R.string.check_in_description))
    PlaceTextField(draft.description, form.idle, "") { form.edit(text = it) }
    Text(text = stringResource(R.string.check_in_rating))
    val labels = listOf(
        R.string.rating_tier_strong_yes, R.string.rating_tier_above_average,
        R.string.rating_tier_below_average, R.string.rating_tier_strong_no,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val score = 4 - index
            val active = draft.score == score
            val colors = SaltTheme.colors
            Text(
                text = stringResource(label),
                color = if (active) colors.highlight else colors.text,
                modifier = Modifier.clip(CircleShape).semantics { selected = active }
                    .background(if (active) colors.highlight.copy(alpha = 0.12f) else Color.Transparent)
                    .border(1.dp, if (active) colors.highlight else colors.stroke, CircleShape)
                    .clickable(enabled = form.idle) { form.edit(score = score.takeUnless { active }) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun CheckInPhotos(form: CheckInForm) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photos = form.draft.photos
    val enabled = form.idle && photos.size < 3
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, 3 - photos.size))) {
        scope.launch { form.addPhotos(it) }
    }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        scope.launch { form.addPhotos(listOfNotNull(it)) }
    }
    val shot = remember { File(context.cacheDir, "check-in/photo.jpg") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        scope.launch {
            try {
                form.addPhotos(if (saved) listOf(android.net.Uri.fromFile(shot)) else emptyList())
            } finally {
                check(!shot.exists() || shot.delete())
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.check_in_photos, photos.size),
            color = if (enabled) SaltTheme.colors.text else SaltTheme.colors.subText,
            modifier = Modifier.weight(1f, fill = false).clip(CircleShape)
                .border(1.dp, SaltTheme.colors.stroke, CircleShape)
                .clickable(enabled = enabled) {
                    form.pickPhotos {
                        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        if (photos.size == 2) single.launch(request) else gallery.launch(request)
                    }
                }.padding(horizontal = 18.dp, vertical = 12.dp),
        )
        Icon(
            imageVector = Icons.Outlined.PhotoCamera,
            contentDescription = stringResource(R.string.avatar_source_camera),
            tint = if (enabled) SaltTheme.colors.text else SaltTheme.colors.subText,
            modifier = Modifier.size(46.dp).clip(CircleShape)
                .border(1.dp, SaltTheme.colors.stroke, CircleShape)
                .clickable(enabled = enabled) {
                    form.pickPhotos {
                        val folder = requireNotNull(shot.parentFile)
                        check(folder.isDirectory || folder.mkdirs())
                        camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shot))
                    }
                }.padding(11.dp),
        )
    }
    if (photos.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { index, bytes ->
            Box {
                AsyncImage(
                    model = bytes, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(76.dp).clip(SaltTheme.shapes.small),
                )
                Icon(
                    imageVector = Icons.Outlined.Close, tint = Color.White,
                    contentDescription = stringResource(R.string.check_in_remove, index + 1),
                    modifier = Modifier.align(Alignment.TopEnd).size(32.dp).clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)).clickable(enabled = form.idle) {
                            form.edit(photos = photos - bytes)
                        }.padding(6.dp),
                )
            }
        }
    }
}
