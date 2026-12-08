package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.api.model.PlaceDiary
import cc.dinnerparty.compose.api.model.PlaceDiaryAuthor
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import cc.dinnerparty.compose.ui.viewmodel.PlaceDiaryFeed
import cc.dinnerparty.compose.utils.ImageUrls
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import java.time.LocalDate

/**
 * 地点卡片上拉后的详情区，顺序与 web 的 `PlaceCardDetails` 一致：
 * 地址 → 相关日记 → 菜品 → 菜单 → 打卡照片 → 都没有时给一句提示。
 *
 * 「查看完整日记」「记录这家店」依赖日记模块，暂时只提示未接入。
 */
@Composable
internal fun PlaceCardDetails(place: Place, ops: PlaceCardOps) {
    val details = ops.details
    val placeId = place.id
    val mutedColor = SaltTheme.colors.subText
    var preview by remember(place.id) { mutableStateOf<String?>(null) }

    // 展开后才首次请求相关日记，换地点时状态会被重置
    LaunchedEffect(placeId) {
        if (placeId != null) details.onLoadDiaries(placeId)
    }

    val exterior = remember(place.exteriorImages) { cleanImages(place.exteriorImages) }
    val menu = remember(place.menuImages) { cleanImages(place.menuImages) }
    val checkin = remember(place.checkinImages) { cleanImages(place.checkinImages) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SaltTheme.colors.stroke)
        )
        Spacer(modifier = Modifier.height(12.dp))

        PlaceCardAddress(place.address)

        PlaceDiarySection(feed = details.diaries, ops = details)

        PlaceImageGroup(
            title = stringResource(R.string.place_details_exterior_images),
            images = exterior,
            onPreview = { preview = it }
        )
        PlaceImageGroup(
            title = stringResource(R.string.place_details_menu_images),
            images = menu,
            onPreview = { preview = it }
        )
        PlaceImageGroup(
            title = stringResource(R.string.place_details_checkin_images),
            images = checkin,
            onPreview = { preview = it }
        )

        if (exterior.isEmpty() && menu.isEmpty() && checkin.isEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.place_details_no_images),
                modifier = Modifier.fillMaxWidth(),
                color = mutedColor,
                fontSize = 13.sp,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center
            )
        }
    }

    PlaceImagePreviewDialog(url = preview, onDismiss = { preview = null })
}

/** 相关日记：标题带篇数，失败给提示与重试，没有就给「记录这家店」入口。 */
@Composable
internal fun PlaceDiarySection(feed: PlaceDiaryFeed, ops: PlaceDetailsOps) {
    val mutedColor = SaltTheme.colors.subText
    val showCount = feed.total > 0 && feed.items.isNotEmpty()

    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = if (showCount) {
            stringResource(R.string.place_details_diaries_count, feed.total)
        } else {
            stringResource(R.string.place_details_diaries)
        },
        color = mutedColor,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )

    when {
        feed.errorMessage != null -> {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = feed.errorMessage ?: stringResource(R.string.place_details_diaries_failed),
                    modifier = Modifier.weight(1f),
                    color = dinnerPartySemanticColors().danger,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.place_details_diaries_retry),
                    modifier = Modifier.clickable(onClick = ops.onRetryDiaries),
                    color = SaltTheme.colors.highlight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        feed.isLoading -> {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.place_details_diaries_loading),
                color = mutedColor,
                fontSize = 12.sp
            )
        }

        feed.items.isEmpty() -> {
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.place_details_diaries_empty),
                    color = mutedColor,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.place_details_diaries_record),
                    modifier = Modifier.clickable { ops.onRecordDiary() },
                    color = SaltTheme.colors.highlight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        else -> {
            feed.items.forEach { diary ->
                PlaceDiaryCard(diary = diary, ops = ops)
            }
            if (feed.nextCursor != null) {
                Spacer(modifier = Modifier.height(8.dp))
                PlaceOutlineButton(
                    label = stringResource(
                        if (feed.isLoadingMore) R.string.place_details_diaries_loading
                        else R.string.place_details_diaries_view_all
                    ),
                    enabled = !feed.isLoadingMore,
                    onClick = ops.onLoadMoreDiaries
                )
            }
        }
    }
}

/** 一篇相关日记：作者与日期、标题、片段文字、最多三张照片、查看完整日记。 */
@Composable
private fun PlaceDiaryCard(diary: PlaceDiary, ops: PlaceDetailsOps) {
    val shape = SaltTheme.shapes.small
    val mutedColor = SaltTheme.colors.subText

    Spacer(modifier = Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clip(shape)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 默认头像垫底，有地址再叠一层，加载失败时自然露出默认头像
            Box(
                modifier = Modifier
                    .size(DiaryAvatarSize)
                    .clip(CircleShape)
            ) {
                Image(
                    painter = painterResource(R.drawable.default_avatar),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                val avatar = avatarModel(diary.author)
                if (avatar != null) {
                    AsyncImage(
                        model = avatar,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = diary.author?.username.orEmpty(),
                modifier = Modifier.weight(1f, fill = false),
                color = mutedColor,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = diaryDateText(diary),
                color = mutedColor,
                fontSize = 12.sp,
                maxLines = 1
            )
        }

        val title = diary.title.orEmpty().trim()
        if (title.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 20.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        diary.stops.asSequence()
            .flatMap { it.excerpt.asSequence() }
            .mapNotNull { it.text?.trim() }
            .filter { it.isNotEmpty() }
            .forEach { text ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = text,
                    color = SaltTheme.colors.text,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

        if (diary.mediaIds.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                diary.mediaIds.take(DiaryPhotoLimit).forEach { id ->
                    val url = ImageUrls.publicDiaryMediaUrl(diary.publicId, id)
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        modifier = Modifier
                            .size(DiaryPhotoSize)
                            .clip(SaltTheme.shapes.small)
                            .clickable { ops.onOpenDiary(diary) },
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.place_details_diaries_view_full),
            modifier = Modifier.clickable { ops.onOpenDiary(diary) },
            color = SaltTheme.colors.highlight,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 一组图片，竖向排满整行，点按看大图。 */
@Composable
internal fun PlaceImageGroup(title: String, images: List<String>, onPreview: (String) -> Unit) {
    if (images.isEmpty()) return

    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = title,
        color = SaltTheme.colors.subText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold
    )
    images.forEach { raw ->
        val url = ImageUrls.thumbnail(raw)
        if (url == null) return@forEach
        Spacer(modifier = Modifier.height(8.dp))
        AsyncImage(
            model = url,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .clip(SaltTheme.shapes.small)
                .clickable { onPreview(url) },
            contentScale = ContentScale.Crop
        )
    }
}

/** 图片大图预览，黑底加右上角关闭，点空白也能关。 */
@Composable
internal fun PlaceImagePreviewDialog(url: String?, onDismiss: () -> Unit) {
    if (url == null) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PreviewScrim)
                .clickable(onClick = onDismiss)
        ) {
            AsyncImage(
                model = url,
                contentDescription = stringResource(R.string.place_details_image_preview),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentScale = ContentScale.Fit
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(ClosePreviewSize)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.place_details_close_preview),
                    modifier = Modifier.size(20.dp),
                    tint = Color.White
                )
            }
        }
    }
}

/** 描边小按钮，「查看全部」用 */
@Composable
private fun PlaceOutlineButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = SaltTheme.shapes.small
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (enabled) SaltTheme.colors.text
            else SaltTheme.colors.text.copy(alpha = DisabledAlpha),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 日记日期，与 web 的 `formatRange(record_date || start_date, end_date)` 一致：
 * 有 `record_date` 时只用它，否则用起止日。
 */
@Composable
private fun diaryDateText(diary: PlaceDiary): String {
    val record = diary.recordDate?.takeIf { it.isNotBlank() }
    if (record != null) return formatDay(record)
    return formatRange(diary.startDate, diary.endDate)
}

/** 区间，起点与终点相同就只显示一个日期。 */
@Composable
private fun formatRange(start: String?, end: String?): String {
    val from = start?.trim().orEmpty()
    val to = end?.trim().orEmpty()
    return if (to.isEmpty() || to == from) formatDay(from) else "${formatDay(from)} – ${formatDay(to)}"
}

/** 今天、同年显示月日、跨年显示完整日期。 */
@Composable
private fun formatDay(value: String?): String {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return stringResource(R.string.place_details_date_none)

    val today = remember { LocalDate.now() }
    if (raw == today.toString()) return stringResource(R.string.place_details_date_today)

    val parsed = remember(raw) { runCatching { LocalDate.parse(raw) }.getOrNull() } ?: return raw
    return if (parsed.year == today.year) {
        stringResource(R.string.place_details_date_month_day, parsed.monthValue, parsed.dayOfMonth)
    } else {
        stringResource(
            R.string.place_details_date_full,
            parsed.year,
            parsed.monthValue,
            parsed.dayOfMonth
        )
    }
}

/** 作者头像地址，最终行为与 web 的 resolveAvatarUrl 一致，取不到时返回 null 用默认头像。 */
private fun avatarModel(author: PlaceDiaryAuthor?): String? =
    ImageUrls.avatarUrl(
        raw = author?.avatarUrl,
        hasAvatar = author?.hasAvatar == true,
        userId = author?.id
    )

/** 去掉空地址，预览时不用再判空 */
internal fun cleanImages(images: List<String>?): List<String> =
    images.orEmpty().filter { it.isNotBlank() }

/** 从 web 对齐的取值 */
private val DiaryAvatarSize = 20.dp
private val DiaryPhotoSize = 74.dp
private const val DiaryPhotoLimit = 3
private val ClosePreviewSize = 44.dp
private val PreviewScrim = Color(0xE6101010)
private const val DisabledAlpha = 0.55f
