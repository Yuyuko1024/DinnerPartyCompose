package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SentimentVeryDissatisfied
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.Place
import cc.dinnerparty.compose.data.model.RatingTier
import cc.dinnerparty.compose.data.model.lastModifiedDate
import cc.dinnerparty.compose.data.model.lastModifierName
import cc.dinnerparty.compose.data.model.ratingAverageOrNull
import cc.dinnerparty.compose.ui.theme.DinnerPartySemanticColors
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import cc.dinnerparty.compose.ui.viewmodel.PlaceRatingUiState
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import java.util.Locale

/** 卡片的显示条件 */
class PlaceCardFlags(
    val external: Boolean = false,
    val canEdit: Boolean = false,
    val navigable: Boolean = true,
)

/** 收藏按钮状态 */
class FavoriteMark(
    val favorited: Boolean = false,
    val enabled: Boolean = false,
)

/** 一级动作 */
class PlaceCardActions(
    val onNavigate: () -> Unit = {},
    val onFavorite: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onEdit: () -> Unit = {},
)

/** 需要面板承载的动作 */
class PlacePanelActions(
    val onComment: () -> Unit = {},
    val onCheckIn: () -> Unit = {},
    val onRating: () -> Unit = {},
)

/** 卡片右上角之外的更多操作 */
class PlaceMenuOps(
    val open: Boolean = false,
    val onOpen: () -> Unit = {},
    val onDismiss: () -> Unit = {},
    val onShare: () -> Unit = {},
)

/** 评价面板的开关与状态 */
class PlaceRatingOps(
    val open: Boolean = false,
    val state: PlaceRatingUiState = PlaceRatingUiState(),
    val onSelect: (Int) -> Unit = {},
    val onWithdraw: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** 地点卡片里的操作与可用性 */
class PlaceCardOps(
    val flags: PlaceCardFlags = PlaceCardFlags(),
    val favorite: FavoriteMark = FavoriteMark(),
    val actions: PlaceCardActions = PlaceCardActions(),
    val panels: PlacePanelActions = PlacePanelActions(),
    val menu: PlaceMenuOps = PlaceMenuOps(),
    val rating: PlaceRatingOps = PlaceRatingOps(),
)

@Composable
internal fun PlaceCardContent(
    place: Place,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onExpand: () -> Unit = {},
    ops: PlaceCardOps = PlaceCardOps(),
) {
    val semanticColors = dinnerPartySemanticColors()

    Column(modifier = modifier.padding(CardPadding)) {
        PlaceCardTitle(name = place.name.orEmpty(), onClose = onClose)
        if (ops.flags.external) {
            PlaceCardAddress(place.address)
        } else {
            PlaceCardDescription(
                description = place.description,
                expanded = expanded,
                onExpand = onExpand
            )
            PlaceCardMeta(category = place.category, perPersonCost = place.perPersonCost)
            PlaceCardRating(
                place = place,
                semanticColors = semanticColors,
                onRating = ops.panels.onRating
            )
            if (expanded) {
                PlaceCardAddress(place.address)
            }
            PlaceCardLastModified(place = place)
        }
        PlaceActionRow(ops = ops)
    }
}

@Composable
private fun PlaceCardTitle(name: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = name,
            modifier = Modifier.weight(1f),
            color = SaltTheme.colors.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .size(CloseButtonSize)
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

/** 外部地点只显示地址。 */
@Composable
private fun PlaceCardAddress(address: String?) {
    val normalized = remember(address) {
        address.orEmpty().replace(Whitespace, " ").trim()
    }
    if (normalized.isEmpty()) return

    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = normalized,
        color = SaltTheme.colors.subText,
        fontSize = 13.sp,
        lineHeight = 20.sp
    )
}

/**
 * 简介。收起时超过 [DescriptionLimit] 字就截断加省略号，展开时显示全文。
 */
@Composable
private fun PlaceCardDescription(
    description: String?,
    expanded: Boolean,
    onExpand: () -> Unit
) {
    val normalized = remember(description) {
        description.orEmpty().replace(Whitespace, " ").trim()
    }
    if (normalized.isEmpty()) return

    val openDetails = stringResource(R.string.place_card_open_details)
    val hasMore = normalized.length > DescriptionLimit
    val body = if (!expanded && hasMore) normalized.take(DescriptionLimit).trimEnd() + "…" else normalized
    val mutedColor = SaltTheme.colors.subText
    val expandable = hasMore && !expanded

    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = buildAnnotatedString {
            append(body)
            if (expandable) {
                withStyle(SpanStyle(color = mutedColor)) {
                    append(" ")
                    append(openDetails)
                }
            }
        },
        modifier = if (expandable) Modifier.clickable(onClick = onExpand) else Modifier,
        color = SaltTheme.colors.text,
        fontSize = 13.sp,
        lineHeight = 20.sp
    )
}

@Composable
private fun PlaceCardMeta(category: String?, perPersonCost: Int?) {
    Spacer(modifier = Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            // 分类缺失时显示一个短横
            text = stringResource(R.string.place_card_category, category ?: "-"),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (perPersonCost != null) {
            Text(
                text = stringResource(R.string.place_card_per_person_cost, perPersonCost),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

/** 评价摘要行，整行点开评价面板。 */
@Composable
private fun PlaceCardRating(
    place: Place,
    semanticColors: DinnerPartySemanticColors,
    onRating: () -> Unit,
) {
    val average = place.ratingAverageOrNull()
    val tier = RatingTier.forAverage(average)
    val tierLabel = ratingTierLabel(tier)
    val count = place.ratingCount ?: 0
    val rowShape = SaltTheme.shapes.small

    val summary = if (tierLabel != null && average != null) {
        stringResource(R.string.rating_summary, tierLabel, formatAverage(average), count)
    } else {
        stringResource(R.string.rating_summary_empty)
    }

    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RatingRowMinHeight)
            .clip(rowShape)
            .clickable(onClick = onRating)
            .border(1.dp, SaltTheme.colors.stroke, rowShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (tier != null) ratingTierIcon(tier) else Icons.Outlined.RateReview,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (tier != null) ratingTierColor(tier, semanticColors) else SaltTheme.colors.subText
        )
        Spacer(modifier = Modifier.width(CardGap))
        Text(
            text = summary,
            modifier = Modifier.weight(1f),
            color = SaltTheme.colors.text,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(CardGap))
        Text(
            text = stringResource(R.string.rating_action_rate),
            color = SaltTheme.colors.highlight,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = SaltTheme.colors.subText
        )
    }
}

@Composable
private fun PlaceCardLastModified(place: Place) {
    val modifierName = place.lastModifierName() ?: "-"
    val date = place.lastModifiedDate() ?: "-"

    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.place_card_last_modified, "$modifierName · $date"),
        color = SaltTheme.colors.subText,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** 一级动作行，外部地点只有导航 收藏 添加 */
@Composable
private fun PlaceActionRow(ops: PlaceCardOps) {
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PlaceCardAction(
            icon = Icons.Outlined.NearMe,
            contentDescription = stringResource(R.string.place_action_navigate),
            label = stringResource(R.string.place_action_navigate),
            onClick = ops.actions.onNavigate.takeIf { ops.flags.navigable },
        )
        PlaceCardAction(
            icon = if (ops.favorite.favorited) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = stringResource(
                if (ops.favorite.favorited) R.string.place_action_unfavorite else R.string.action_favorites
            ),
            tint = if (ops.favorite.favorited) SaltTheme.colors.highlight else null,
            onClick = ops.actions.onFavorite.takeIf { ops.favorite.enabled },
        )
        if (ops.flags.external) {
            PlaceCardAction(
                icon = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.action_add),
                onClick = ops.actions.onAdd,
            )
        } else {
            PlaceCardAction(
                icon = Icons.Outlined.ChatBubbleOutline,
                contentDescription = stringResource(R.string.place_action_comment),
                onClick = ops.panels.onComment,
            )
            PlaceCardAction(
                icon = Icons.Outlined.MyLocation,
                contentDescription = stringResource(R.string.place_action_check_in),
                onClick = ops.panels.onCheckIn,
            )
            PlaceCardAction(
                icon = Icons.Outlined.MoreHoriz,
                contentDescription = stringResource(R.string.action_more),
                onClick = ops.menu.onOpen,
            )
        }
    }
}

@Composable
private fun PlaceCardAction(
    icon: ImageVector,
    contentDescription: String,
    label: String? = null,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val btnShape = SaltTheme.shapes.small
    Row(
        modifier = Modifier
            .heightIn(min = ActionButtonMinSize)
            .widthIn(min = ActionButtonMinSize)
            .clip(btnShape)
            .border(1.dp, SaltTheme.colors.stroke, btnShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp),
            tint = tint ?: SaltTheme.colors.text
        )
        if (label != null) {
            Text(
                text = label,
                color = tint ?: SaltTheme.colors.text,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/** 档位词，无档位时返回 null。 */
@Composable
internal fun ratingTierLabel(tier: RatingTier?): String? = when (tier) {
    null -> null
    RatingTier.STRONG_YES -> stringResource(R.string.rating_tier_strong_yes)
    RatingTier.ABOVE_AVERAGE -> stringResource(R.string.rating_tier_above_average)
    RatingTier.BELOW_AVERAGE -> stringResource(R.string.rating_tier_below_average)
    RatingTier.STRONG_NO -> stringResource(R.string.rating_tier_strong_no)
}

internal fun ratingTierIcon(tier: RatingTier): ImageVector = when (tier) {
    RatingTier.STRONG_YES -> Icons.Outlined.SentimentVerySatisfied
    RatingTier.ABOVE_AVERAGE -> Icons.Outlined.SentimentSatisfied
    RatingTier.BELOW_AVERAGE -> Icons.Outlined.SentimentDissatisfied
    RatingTier.STRONG_NO -> Icons.Outlined.SentimentVeryDissatisfied
}

internal fun ratingTierColor(tier: RatingTier, colors: DinnerPartySemanticColors): Color = when (tier) {
    RatingTier.STRONG_YES -> colors.strongYes
    RatingTier.ABOVE_AVERAGE -> colors.aboveAverage
    RatingTier.BELOW_AVERAGE -> colors.belowAverage
    RatingTier.STRONG_NO -> colors.danger
}

/** 固定一位小数 */
private fun formatAverage(average: Double): String = String.format(Locale.US, "%.1f", average)

private val CardPadding = 16.dp
private val CardGap = 6.dp
private val CloseButtonSize = 24.dp
private val RatingRowMinHeight = 40.dp
private val ActionButtonMinSize = 44.dp

/** 简介预览的字数上限 */
private const val DescriptionLimit = 80

private val Whitespace = Regex("\\s+")
