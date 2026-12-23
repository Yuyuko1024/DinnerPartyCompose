package cc.dinnerparty.compose.ui.view.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.ApiException
import cc.dinnerparty.compose.api.model.PublicJourney
import cc.dinnerparty.compose.api.model.PublicStop
import cc.dinnerparty.compose.data.repo.JourneyRepo
import cc.dinnerparty.compose.ui.view.content.DiaryAuthor
import cc.dinnerparty.compose.ui.view.content.journeyRangeLabel
import com.moriafly.salt.ui.SaltTheme
import kotlinx.coroutines.CancellationException

@Composable
internal fun JourneyPublicPage(
    publicId: String,
    stopId: String?,
    onBack: () -> Unit,
    onPlace: (Long) -> Unit,
) {
    val colors = SaltTheme.colors
    var retry by remember(publicId) { mutableIntStateOf(0) }
    var journey by remember(publicId) { mutableStateOf<PublicJourney?>(null) }
    var failure by remember(publicId) { mutableStateOf<Int?>(null) }
    LaunchedEffect(publicId, retry) {
        failure = null
        try {
            journey = JourneyRepo().publicJourney(publicId)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            failure = when ((error as? ApiException)?.httpCode) {
                403, 404, 410 -> R.string.journey_public_unavailable
                else -> R.string.place_details_diaries_failed
            }
        }
    }
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().background(colors.background).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val diary = journey
        val message = failure
        JourneyHeader(diary?.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.journey_entry_title), onBack)
        when {
            message != null -> {
                Text(stringResource(message), Modifier.padding(24.dp), color = colors.subText)
                OutlineAction(stringResource(R.string.journey_reload)) { retry++ }
            }
            diary == null -> CircularProgressIndicator(Modifier.padding(24.dp), color = colors.highlight)
            else -> {
                val focus = diary.stops.indexOfFirst { it.id == stopId }
                val list = rememberLazyListState(initialFirstVisibleItemIndex = focus + 1)
                LazyColumn(
                    state = list,
                    modifier = Modifier.widthIn(max = 660.dp).fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            DiaryAuthor(diary.author, journeyRangeLabel(diary.startDate, diary.endDate))
                            Text(diary.title, color = colors.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                            val count = stringResource(R.string.journey_stop_total, diary.stops.size)
                            val tag = if (diary.aiAssisted) " · " + stringResource(R.string.journey_ai_assisted) else ""
                            Text(count + tag, color = colors.subText, fontSize = 14.sp)
                            listOfNotNull(diary.summary, diary.text).filter(String::isNotBlank).forEach { body ->
                                Text(body, color = colors.text, fontSize = 16.sp, lineHeight = 26.sp)
                            }
                            PublicPhotos(publicId, diary.entryMediaIds)
                        }
                    }
                    items(diary.stops, key = { it.id }) { stop ->
                        PublicStopCard(stop, publicId, stop.id == stopId, onPlace)
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicStopCard(stop: PublicStop, publicId: String, focused: Boolean, onPlace: (Long) -> Unit) {
    val colors = SaltTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(colors.subBackground, shape)
            .border(1.dp, if (focused) colors.highlight else colors.stroke, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("${stop.index + 1}. ${stop.name}", color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        if (stop.unverified) Text(stringResource(R.string.journey_unverified), color = colors.subText, fontSize = 13.sp)
        stop.at?.takeIf(String::isNotBlank)?.let { Text(it.replace('T', ' '), color = colors.subText, fontSize = 13.sp) }
        stop.address?.takeIf(String::isNotBlank)?.let { Text(it, color = colors.subText, fontSize = 14.sp) }
        stop.excerpt.mapNotNull { it.text }.filter(String::isNotBlank).forEach { quote ->
            Text(quote, color = colors.text, fontSize = 15.sp, lineHeight = 24.sp)
        }
        PublicPhotos(publicId, stop.mediaIds)
        stop.placeId?.let { id ->
            OutlineAction(stringResource(R.string.journey_show_place)) { onPlace(id) }
        }
    }
}

@Composable
private fun PublicPhotos(publicId: String, photos: List<String>) {
    if (photos.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEach { id -> JourneyThumb(id, publicId) }
    }
}
