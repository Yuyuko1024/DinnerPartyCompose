package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import cc.dinnerparty.compose.data.repo.JourneyRepo
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiClient
import cc.dinnerparty.compose.api.AuthTokenHolder
import cc.dinnerparty.compose.data.journey.array
import cc.dinnerparty.compose.data.journey.str
import cc.dinnerparty.compose.ui.view.component.GlassDialog
import cc.dinnerparty.compose.utils.ImageUrls
import coil3.compose.AsyncImage
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.google.gson.JsonObject
import com.moriafly.salt.ui.SaltTheme

@Composable
internal fun journeyImage(id: String, publicId: String? = null): ImageRequest {
    val context = LocalContext.current
    val token = if (publicId == null) AuthTokenHolder.token else null
    return remember(id, publicId, token, context) {
        val url = if (publicId == null) {
            ApiClient.BASE_URL + "api/journeys/media/" + android.net.Uri.encode(id)
        } else ImageUrls.publicDiaryMediaUrl(publicId, id)
        ImageRequest.Builder(context)
            .data(url)
            .httpHeaders(NetworkHeaders.Builder().apply {
                if (token != null) set("Authorization", "Bearer $token")
            }.build())
            .diskCachePolicy(CachePolicy.DISABLED)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
    }
}

@Composable
internal fun JourneyThumb(id: String, publicId: String? = null) {
    var open by remember(id) { mutableStateOf(false) }
    val model = journeyImage(id, publicId)
    val label = stringResource(R.string.journey_photo_preview)
    AsyncImage(model, label, Modifier.size(80.dp).clickable { open = true }, contentScale = ContentScale.Crop)
    if (open) Dialog(onDismissRequest = { open = false }) {
        AsyncImage(model, label, Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 600.dp).clickable { open = false })
    }
}

@Composable
internal fun StopPhotoDialog(doc: JsonObject, stop: JsonObject, events: JourneyReviewEvents, onAdd: () -> Unit, close: () -> Unit) {
    val id = stop.str("id")
    val media = doc.array("entry_media_ids").map { it.asString }
    var library by remember { mutableStateOf(emptyList<String>()) }
    var showLibrary by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showLibrary) {
        if (!showLibrary) return@LaunchedEffect
        failure = null
        try {
            library = JourneyRepo().mediaIds()
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (error: Exception) {
            failure = error.localizedMessage
        }
    }
    GlassDialog(onDismissRequest = close) {
        Text(stop.str("name"), color = SaltTheme.colors.text)
        OutlineAction(stringResource(if (showLibrary) R.string.journey_entry_photos else R.string.journey_library)) {
            showLibrary = !showLibrary
        }
        val choices = if (showLibrary) library else media
        if (failure != null && showLibrary) Text(failure.orEmpty(), color = SaltTheme.colors.error)
        else if (choices.isEmpty()) Text(stringResource(R.string.journey_review_no_photos), color = SaltTheme.colors.subText)
        LazyVerticalGrid(GridCells.Adaptive(88.dp), Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
            items(choices, key = { it }) { photo ->
                val linked = stop.array("media_ids").any { it.asString == photo }
                Column(Modifier.padding(4.dp)) {
                    JourneyThumb(photo)
                    OutlineAction(stringResource(if (linked) R.string.journey_unlink_photo else R.string.journey_review_photo_assign_short)) {
                        if (linked) events.onUnassignPhoto(photo, id) else events.onAssignPhoto(photo, id)
                    }
                }
            }
        }
        OutlineAction(stringResource(R.string.journey_compose_photo_add),
            enabled = media.size < EntryPhotoLimitInt && stop.array("media_ids").size() < StopPhotoLimitInt, onClick = onAdd)
        OutlineAction(stringResource(android.R.string.ok), onClick = close)
    }
}
