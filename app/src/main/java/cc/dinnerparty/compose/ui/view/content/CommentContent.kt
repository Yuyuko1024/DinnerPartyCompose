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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.PlaceComment
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import cc.dinnerparty.compose.ui.view.component.YesNoContentDialog
import cc.dinnerparty.compose.ui.viewmodel.CommentUiState
import cc.dinnerparty.compose.utils.CommentText
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi

/** 评论面板的回调 */
class CommentEvents(
    val onContent: (String) -> Unit = {},
    val onScore: (Int) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** 评论面板要渲染的东西 */
data class CommentUi(
    val state: CommentUiState = CommentUiState(),
    val events: CommentEvents = CommentEvents(),
)

/**
 * 写评论的面板：只有评论与评价两项，评价必填（后端要求先有评价才能评论）。
 * 与 web `ManagePanel` 的 comment 模式一致：提交在标题栏，删除自己的评论在最下方。
 */
@OptIn(UnstableSaltUiApi::class)
@Composable
fun CommentContent(
    state: CommentUiState,
    events: CommentEvents,
    modifier: Modifier = Modifier,
) {
    val colors = dinnerPartySemanticColors()
    var confirmingDelete by remember(state.commentId) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(FormPadding)
    ) {
        CommentHeader(
            title = if (state.placeName.isBlank()) {
                stringResource(R.string.comment_title)
            } else {
                stringResource(R.string.comment_title_with_name, state.placeName)
            },
            canSubmit = state.canSubmit,
            submitting = state.saving,
            onSubmit = events.onSubmit,
            onClose = events.onClose,
        )

        Spacer(modifier = Modifier.height(SectionGap))

        Text(
            text = stringResource(R.string.comment_label),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        PlaceTextField(
            value = state.content,
            enabled = !state.busy,
            placeholder = stringResource(R.string.comment_placeholder),
            onChange = events.onContent,
        )

        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = stringResource(R.string.comment_notice),
                modifier = Modifier.weight(1f),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.comment_counter, state.length, CommentText.MaxLength),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
            )
        }

        if (state.commentStatus == "rejected") {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.comment_rejected_notice),
                color = colors.belowAverage,
                fontSize = 12.sp,
            )
        }

        Spacer(modifier = Modifier.height(SectionGap))
        Text(
            text = stringResource(R.string.comment_rating_label),
            color = SaltTheme.colors.subText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))

        val selected = state.score
        val enabled = !state.busy && !state.scoreLoading
        TierScores.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { score ->
                    RatingOption(
                        score = score,
                        selected = selected == score,
                        disabled = !enabled,
                        onClick = { events.onScore(score) },
                        colors = colors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.error != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = state.error,
                color = colors.danger,
                fontSize = 12.sp,
            )
        }

        if (state.commentId != null) {
            Spacer(modifier = Modifier.height(12.dp))
            // 主题没有 destructive 按钮样式，用主色之外的危险色文字按钮，和评价面板的撤回一致
            Text(
                text = stringResource(R.string.comment_delete),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SaltTheme.shapes.medium)
                    .clickable(enabled = !state.busy) { confirmingDelete = true }
                    .padding(vertical = 12.dp),
                color = colors.danger.copy(alpha = if (state.busy) 0.55f else 1f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (confirmingDelete) {
        YesNoContentDialog(
            title = stringResource(R.string.comment_delete_title),
            onDismissRequest = { confirmingDelete = false },
            onConfirm = {
                confirmingDelete = false
                events.onDelete()
            },
            enabled = !state.busy,
            cancelText = stringResource(R.string.action_cancel),
            confirmText = stringResource(R.string.comment_delete),
        )
    }
}

/** 标题栏：提交在左，标题居中，关闭在右（与 m01521 截图一致） */
@Composable
private fun CommentHeader(
    title: String,
    canSubmit: Boolean,
    submitting: Boolean,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(
                if (submitting) R.string.comment_submitting else R.string.comment_submit
            ),
            modifier = Modifier
                .clip(SaltTheme.shapes.small)
                .clickable(enabled = canSubmit, onClick = onSubmit)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            color = if (canSubmit) SaltTheme.colors.highlight else SaltTheme.colors.subText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            color = SaltTheme.colors.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .size(CloseSize)
                .clip(CircleShape)
                .clickable(enabled = !submitting, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.place_card_close),
                modifier = Modifier.size(18.dp),
                tint = SaltTheme.colors.subText,
            )
        }
    }
}

/** 多行评论输入框 */
@Composable
internal fun PlaceTextField(
    value: String,
    enabled: Boolean,
    placeholder: String,
    onChange: (String) -> Unit,
) {
    val shape = SaltTheme.shapes.small
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ContentMinHeight)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                color = SaltTheme.colors.subText,
                fontSize = 14.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FieldMinHeight),
            textStyle = TextStyle(
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        )
    }
}

/** 评价档位从高到低，两列排 */
private val TierScores = listOf(4, 3, 2, 1)

/**
 * 接在地点描述后面的住民评论：每条一行「住民名：评论」，自己那条未公开时后面跟一句小字。
 * 最后是「写评论 / 修改我的评论」，`onWrite` 为空时不显示。
 */
@Composable
internal fun PlaceCommentLines(
    comments: List<PlaceComment>,
    writeLabel: String,
    onWrite: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (comments.isEmpty() && onWrite == null) return
    Column(modifier = modifier) {
        comments.forEach { comment ->
            val username = comment.username?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.comment_anonymous)
            val note = when {
                !comment.mine -> null
                comment.reviewing -> stringResource(R.string.comment_status_reviewing)
                comment.status == PlaceComment.StatusRejected ->
                    stringResource(R.string.comment_status_rejected)
                else -> null
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.comment_line,
                        username,
                        comment.content.orEmpty()
                    ),
                    modifier = Modifier.weight(1f, fill = false),
                    color = SaltTheme.colors.text,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
                if (note != null) {
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.comment_status_wrap, note),
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                    )
                }
            }
        }
        if (onWrite != null && writeLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = writeLabel,
                modifier = Modifier
                    .clip(SaltTheme.shapes.small)
                    .clickable(onClick = onWrite)
                    .padding(vertical = 4.dp),
                color = SaltTheme.colors.highlight,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private val FormPadding = 16.dp
private val SectionGap = 14.dp
private val CloseSize = 24.dp
private val ContentMinHeight = 140.dp
private val FieldMinHeight = 118.dp
