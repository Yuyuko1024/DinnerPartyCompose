package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.PlaceRatingState
import cc.dinnerparty.compose.api.model.RatingQuota
import cc.dinnerparty.compose.api.model.RatingSummary
import cc.dinnerparty.compose.data.model.RatingTier
import cc.dinnerparty.compose.data.model.tierOf
import cc.dinnerparty.compose.ui.theme.DinnerPartySemanticColors
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import cc.dinnerparty.compose.ui.viewmodel.PlaceRatingUiState
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import java.util.Locale

/** 分布条形状 */
private val BarShape = RoundedCornerShape(50)

/** 选项按钮形状 */
private val OptionShape = RoundedCornerShape(12.dp)

/** 未选中时选项的底色透明度 */
private const val OptionFillAlpha = 0.14f

/** 分布条高度 */
private val BarHeight = 6.dp

/** 人数少于一屏时提示参考性弱 */
private const val FewRatings = 3

/** 均分低于它算偏低 */
private const val LowAverage = 2.5

/** 档位顺序，权重从高到低 */
private val TierScores = listOf(4, 3, 2, 1)

/**
 * 评价面板内容
 * 读状态、选档位、撤回都在这里完成
 */
@Composable
internal fun PlaceRatingPanelContent(
    state: PlaceRatingUiState,
    onSelect: (Int) -> Unit,
    onWithdraw: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = SaltTheme.colors
    val data = state.data

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = RatingPanelMaxHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.rating_panel_title),
                modifier = Modifier.weight(1f),
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .size(CloseSize)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.place_card_close),
                    modifier = Modifier.size(18.dp),
                    tint = colors.subText
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            data != null -> RatingBody(
                data = data,
                saving = state.saving,
                onSelect = onSelect,
                onWithdraw = onWithdraw,
            )

            state.loading -> RatingHint(text = stringResource(R.string.rating_panel_loading))

            state.error != null -> RatingFailure(message = state.error, onRetry = onRetry)

            else -> RatingHint(text = stringResource(R.string.rating_panel_empty))
        }
    }
}

/** 有数据时的主体 */
@Composable
private fun RatingBody(
    data: PlaceRatingState,
    saving: Boolean,
    onSelect: (Int) -> Unit,
    onWithdraw: () -> Unit,
) {
    val semanticColors = dinnerPartySemanticColors()
    val summary = data.summary ?: RatingSummary()
    val mineScore = data.mine?.score
    val quota = data.quota
    val exhausted = quota != null && !quota.placeCounted && quota.remaining <= 0

    RatingHeader(summary = summary, semanticColors = semanticColors)

    if (summary.count > 0) {
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.rating_panel_distribution),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        TierScores.forEach { score ->
            DistributionRow(score = score, summary = summary, colors = semanticColors)
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    Spacer(modifier = Modifier.height(14.dp))
    Text(
        text = stringResource(R.string.rating_panel_your),
        color = SaltTheme.colors.text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
    )

    Spacer(modifier = Modifier.height(8.dp))
    TierScores.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { score ->
                RatingOption(
                    score = score,
                    selected = mineScore == score,
                    disabled = saving || (exhausted && mineScore != score),
                    onClick = { onSelect(score) },
                    colors = semanticColors,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    Spacer(modifier = Modifier.height(4.dp))
    RatingFooter(
        quota = quota,
        hasMine = data.mine != null,
        saving = saving,
        onWithdraw = onWithdraw,
    )
}

/** 档位与平均分 */
@Composable
private fun RatingHeader(summary: RatingSummary, semanticColors: DinnerPartySemanticColors) {
    val average = summary.average
    val tier = RatingTier.forAverage(average)
    val tierColor = tier?.let { ratingTierColor(it, semanticColors) } ?: SaltTheme.colors.subText

    Row(verticalAlignment = Alignment.Bottom) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ratingTierLabel(tier) ?: stringResource(R.string.rating_panel_empty),
                color = tierColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (tier != null && summary.count > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(tierHintRes(tier)),
                    color = SaltTheme.colors.subText,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = average?.let(::formatAverage) ?: "-",
                color = SaltTheme.colors.text,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.rating_panel_count, summary.count),
                color = SaltTheme.colors.subText,
                fontSize = 11.sp
            )
        }
    }

    if (summary.count in 1 until FewRatings) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.rating_panel_few),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp
        )
    }
    if (average != null && summary.count > 0 && average < LowAverage) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.rating_panel_risk),
            color = semanticColors.danger,
            fontSize = 11.sp
        )
    }
}

/** 一条分布 */
@Composable
private fun DistributionRow(score: Int, summary: RatingSummary, colors: DinnerPartySemanticColors) {
    val tier = tierOf(score)
    val count = summary.countOf(score)
    val fraction = if (summary.maxCount() <= 0) 0f else count.toFloat() / summary.maxCount()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = ratingTierLabel(tier).orEmpty(),
            modifier = Modifier.width(LabelWidth),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(BarHeight)
                .clip(BarShape)
                .background(SaltTheme.colors.stroke)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(BarHeight)
                    .clip(BarShape)
                    .background(ratingTierColor(tier, colors))
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = count.toString(),
            modifier = Modifier.width(CountWidth),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp,
            textAlign = TextAlign.End
        )
    }
}

/** 一个可选档位 评论表单也复用它 */
@Composable
internal fun RatingOption(
    score: Int,
    selected: Boolean,
    disabled: Boolean,
    onClick: () -> Unit,
    colors: DinnerPartySemanticColors,
    modifier: Modifier = Modifier,
) {
    val tier = tierOf(score)
    val tierColor = ratingTierColor(tier, colors)
    val fill = if (selected) tierColor.copy(alpha = OptionFillAlpha) else Color.Transparent

    Row(
        modifier = modifier
            .heightIn(min = OptionMinHeight)
            .clip(OptionShape)
            .background(fill)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) tierColor else SaltTheme.colors.stroke,
                shape = OptionShape
            )
            .clickable(enabled = !disabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = ratingTierIcon(tier),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (selected) tierColor else SaltTheme.colors.subText
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ratingTierLabel(tier).orEmpty(),
                color = if (selected) tierColor else SaltTheme.colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = stringResource(tierHintRes(tier)),
                color = SaltTheme.colors.subText,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 底部额度与撤回 */
@Composable
private fun RatingFooter(
    quota: RatingQuota?,
    hasMine: Boolean,
    saving: Boolean,
    onWithdraw: () -> Unit,
) {
    if (quota == null) {
        Text(
            text = stringResource(R.string.rating_panel_login),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp
        )
        return
    }

    val quotaText = when {
        quota.placeCounted -> stringResource(R.string.rating_panel_quota_counted)
        quota.remaining <= 0 -> stringResource(R.string.rating_panel_quota_empty, quota.limit)
        else -> stringResource(R.string.rating_panel_quota, quota.remaining)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = quotaText,
            modifier = Modifier.weight(1f),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp
        )
        if (hasMine) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.rating_panel_withdraw),
                modifier = Modifier
                    .clip(OptionShape)
                    .clickable(enabled = !saving, onClick = onWithdraw)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                color = SaltTheme.colors.highlight,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun RatingHint(text: String, centered: Boolean = true) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth(),
        color = SaltTheme.colors.subText,
        fontSize = 12.sp,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start
    )
}

@Composable
private fun RatingFailure(message: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            color = SaltTheme.colors.subText,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.rating_panel_retry),
            modifier = Modifier
                .clip(OptionShape)
                .border(1.dp, SaltTheme.colors.stroke, OptionShape)
                .clickable(onClick = onRetry)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            color = SaltTheme.colors.highlight,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

internal fun tierHintRes(tier: RatingTier): Int = when (tier) {
    RatingTier.STRONG_YES -> R.string.rating_tier_hint_strong_yes
    RatingTier.ABOVE_AVERAGE -> R.string.rating_tier_hint_above_average
    RatingTier.BELOW_AVERAGE -> R.string.rating_tier_hint_below_average
    RatingTier.STRONG_NO -> R.string.rating_tier_hint_strong_no
}

/** 固定一位小数 */
private fun formatAverage(average: Double): String = String.format(Locale.US, "%.1f", average)

private val RatingPanelMaxHeight = 560.dp
private val CloseSize = 24.dp
private val LabelWidth = 64.dp
private val CountWidth = 24.dp
private val OptionMinHeight = 52.dp
