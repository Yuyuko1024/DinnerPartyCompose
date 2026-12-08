package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

/** 内容左右内边距，与一级卡片一致 */
private val DetailsPadding = 16.dp

/** 关闭按钮直径 */
private val DetailsCloseSize = 32.dp

/** 简介里的连续空白，与一级卡片同一套压缩规则 */
private val DetailsWhitespace = Regex("\\s+")

/**
 * 地点卡「更多 → 详情与图片」的内容，与 web 的 PlaceDetailBody 同一套：
 * 头部是分类人均、评价行与导航按钮，正文依次是完整简介、地址、相关日记、外观与菜单与打卡图片。
 * 举报只在内容里露一条链接，评论模块尚未接入所以不渲染。
 */
@Composable
internal fun PlaceDetailsContent(
    place: Place,
    ops: PlaceCardOps,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val details = ops.details
    val placeId = place.id
    val semanticColors = dinnerPartySemanticColors()
    val mutedColor = SaltTheme.colors.subText
    var preview by remember(place.id) { mutableStateOf<String?>(null) }

    // 进到这一层就拉一次相关日记，换地点会被重置
    LaunchedEffect(placeId) {
        if (placeId != null) details.onLoadDiaries(placeId)
    }

    val description = remember(place.description) {
        place.description.orEmpty().replace(DetailsWhitespace, " ").trim()
    }
    val exterior = remember(place.exteriorImages) { cleanImages(place.exteriorImages) }
    val menu = remember(place.menuImages) { cleanImages(place.menuImages) }
    val checkin = remember(place.checkinImages) { cleanImages(place.checkinImages) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DetailsPadding, vertical = 8.dp)
    ) {
        DetailsHeader(
            name = place.name.orEmpty(),
            reportEnabled = !ops.flags.external,
            onReport = ops.menu.onReport,
            onClose = onClose
        )

        PlaceCardMeta(category = place.category, perPersonCost = place.perPersonCost)

        if (!ops.flags.external) {
            // 与「更多 → 评价」同一个入口，点了直接弹评价弹窗
            PlaceCardRating(
                place = place,
                semanticColors = semanticColors,
                onRating = ops.menu.onRating
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        PlacePrimaryAction(
            icon = Icons.Outlined.NearMe,
            label = stringResource(R.string.place_action_navigate),
            enabled = ops.flags.navigable,
            onClick = ops.actions.onNavigate,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(SaltTheme.colors.stroke)
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (description.isNotEmpty()) {
            Text(
                text = stringResource(R.string.place_details_description),
                color = mutedColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 住民评论接在描述后面，与 web 的 PlaceCommentList 一致
        PlaceCommentLines(
            comments = details.comments,
            writeLabel = details.commentWriteLabel,
            onWrite = details.onWriteComment,
            modifier = Modifier.padding(top = 8.dp)
        )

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

        Spacer(modifier = Modifier.height(16.dp))
    }

    PlaceImagePreviewDialog(url = preview, onDismiss = { preview = null })
}

/** 标题行：店名、举报、关闭，与 web 的详情面板头部一致。 */
@Composable
private fun DetailsHeader(
    name: String,
    reportEnabled: Boolean,
    onReport: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            color = SaltTheme.colors.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (reportEnabled) {
            Text(
                text = stringResource(R.string.place_action_report),
                modifier = Modifier
                    .clip(SaltTheme.shapes.small)
                    .clickable(onClick = onReport)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                color = SaltTheme.colors.highlight,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .size(DetailsCloseSize)
                .clip(CircleShape)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.place_card_close),
                modifier = Modifier.size(18.dp),
                tint = SaltTheme.colors.subText
            )
        }
    }
}
