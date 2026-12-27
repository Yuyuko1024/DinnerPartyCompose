package cc.dinnerparty.compose.ui.view.content

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.ui.theme.dinnerPartySemanticColors
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import cc.dinnerparty.compose.ui.viewmodel.FeedbackImage
import cc.dinnerparty.compose.ui.viewmodel.FeedbackTypes
import cc.dinnerparty.compose.ui.viewmodel.FeedbackUiState
import cc.dinnerparty.compose.utils.decodeImage
import cc.dinnerparty.compose.utils.toJpegBytes
import coil3.compose.AsyncImage
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import com.moriafly.salt.ui.UnstableSaltUiApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 反馈面板的交互回调。 */
class FeedbackEvents(
    val onType: (String) -> Unit = {},
    val onContent: (String) -> Unit = {},
    val onAddImage: (Uri, ByteArray) -> Unit = { _, _ -> },
    val onRemoveImage: (Uri) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onClose: () -> Unit = {},
)

/** 反馈面板状态与回调的组合。 */
data class FeedbackUi(
    val state: FeedbackUiState = FeedbackUiState(),
    val events: FeedbackEvents = FeedbackEvents(),
    val onOpen: () -> Unit = {},
)

/**
 * 意见反馈（含地点举报）。
 * 与 web `FeedbackPanel.jsx` 一致：类型 + 内容（≤2000 字）+ 最多 4 张图片，一次提交；
 * 原生暂不提供 Markdown 预览。
 */
@OptIn(UnstableSaltUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun FeedbackContent(
    state: FeedbackUiState,
    events: FeedbackEvents,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var typePickerOpen by remember { mutableStateOf(false) }

    val remaining = FeedbackImageLimit - state.images.size
    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(FeedbackImageLimit)
    ) { uris ->
        uris.take(remaining.coerceAtLeast(0)).forEach { uri ->
            scope.launch {
                runCatching {
                    val bitmap = decodeImage(context, uri)
                    withContext(Dispatchers.IO) { bitmap.toJpegBytes() }
                }
                    .onSuccess { bytes -> events.onAddImage(uri, bytes) }
                    .onFailure {
                        Toast.makeText(
                            context,
                            R.string.feedback_error_image,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(FormPadding)
    ) {
        FormHeader(
            canSubmit = state.canSubmit,
            submitting = state.submitting,
            onSubmit = events.onSubmit,
            onClose = events.onClose,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.feedback_intro),
            color = SaltTheme.colors.subText,
            fontSize = 13.sp,
            lineHeight = 20.sp,
        )

        SectionLabel(stringResource(R.string.feedback_type_label))
        TypeRow(
            label = typeLabel(state.type),
            enabled = !state.submitting,
            onClick = { typePickerOpen = true },
        )

        SectionLabel(stringResource(R.string.feedback_content_label))
        ContentField(
            value = state.content,
            enabled = !state.submitting,
            placeholder = stringResource(R.string.feedback_content_placeholder),
            onChange = events.onContent,
        )
        Text(
            text = stringResource(R.string.feedback_counter, state.content.length, FeedbackContentLimit),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )

        SectionLabel(stringResource(R.string.feedback_images_label))
        ImageGrid(
            images = state.images,
            remaining = remaining,
            enabled = !state.submitting,
            onRemove = events.onRemoveImage,
            onAdd = {
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.feedback_images_hint, FeedbackImageLimit),
            color = SaltTheme.colors.subText,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )

        state.error?.let { message ->
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                color = dinnerPartySemanticColors().danger,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
        }
    }

    // 类型下拉：与卡片「更多」菜单同一个列表弹窗
    OverlayDialog(
        visible = typePickerOpen,
        onDismissRequest = { typePickerOpen = false },
    ) {
        PlaceCardMenuContent(
            title = stringResource(R.string.feedback_type_label),
            items = FeedbackTypes.All.map { type ->
                PlaceMenuItem(
                    icon = typeIcon(type),
                    label = typeLabel(type).orEmpty(),
                    onClick = {
                        events.onType(type)
                        typePickerOpen = false
                    },
                )
            },
            onDismiss = { typePickerOpen = false },
        )
    }
}

/** 标题、提交与关闭：关闭在右上（同截图），提交在标题右侧。 */
@Composable
private fun FormHeader(
    canSubmit: Boolean,
    submitting: Boolean,
    onSubmit: () -> Unit,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.feedback_title),
            modifier = Modifier.weight(1f),
            color = SaltTheme.colors.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(
                if (submitting) R.string.feedback_submitting else R.string.feedback_submit
            ),
            modifier = Modifier
                .clip(SaltTheme.shapes.small)
                .clickable(enabled = canSubmit, onClick = onSubmit)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            color = if (canSubmit) SaltTheme.colors.highlight else SaltTheme.colors.subText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Box(
            modifier = Modifier
                .padding(start = 4.dp)
                .size(HeaderSize)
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

/** 分组标题 与 web 的 sectionTitle 一致（13sp 加粗次要色）。 */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp),
        color = SaltTheme.colors.subText,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** 类型选择行 点开列表弹窗。 */
@Composable
private fun TypeRow(label: String?, enabled: Boolean, onClick: () -> Unit) {
    val shape = SaltTheme.shapes.small
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RowMinHeight)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label ?: stringResource(R.string.feedback_type_placeholder),
            modifier = Modifier.weight(1f),
            color = if (label == null) SaltTheme.colors.subText else SaltTheme.colors.text,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = SaltTheme.colors.subText,
        )
    }
}

/** 多行内容输入框。 */
@Composable
private fun ContentField(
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
                .heightIn(min = ContentFieldMinHeight),
            textStyle = TextStyle(
                color = SaltTheme.colors.text,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            ),
            cursorBrush = SolidColor(SaltTheme.colors.highlight),
        )
    }
}

/** 已选图片与添加入口。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImageGrid(
    images: List<FeedbackImage>,
    remaining: Int,
    enabled: Boolean,
    onRemove: (Uri) -> Unit,
    onAdd: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        images.forEach { image ->
            ImageTile(image = image, enabled = enabled, onRemove = { onRemove(image.uri) })
        }
        if (remaining > 0) {
            AddTile(count = images.size, enabled = enabled, onAdd = onAdd)
        }
    }
}

@Composable
private fun ImageTile(image: FeedbackImage, enabled: Boolean, onRemove: () -> Unit) {
    val shape = SaltTheme.shapes.small
    Box(
        modifier = Modifier
            .size(TileSize)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
    ) {
        AsyncImage(
            model = image.uri,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(enabled = enabled, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.feedback_remove_image),
                modifier = Modifier.size(14.dp),
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun AddTile(count: Int, enabled: Boolean, onAdd: () -> Unit) {
    val shape = SaltTheme.shapes.small
    Column(
        modifier = Modifier
            .size(TileSize)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clickable(enabled = enabled, onClick = onAdd),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = stringResource(R.string.feedback_add_image),
            modifier = Modifier.size(20.dp),
            tint = SaltTheme.colors.subText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.feedback_image_count, count, FeedbackImageLimit),
            color = SaltTheme.colors.subText,
            fontSize = 11.sp,
        )
    }
}

/** 类型名称，未选时为 null。 */
@Composable
private fun typeLabel(type: String): String? = when (type) {
    FeedbackTypes.Bug -> stringResource(R.string.feedback_type_bug)
    FeedbackTypes.Suggestion -> stringResource(R.string.feedback_type_suggestion)
    FeedbackTypes.Report -> stringResource(R.string.feedback_type_report)
    FeedbackTypes.Account -> stringResource(R.string.feedback_type_account)
    FeedbackTypes.Other -> stringResource(R.string.feedback_type_other)
    else -> null
}

private fun typeIcon(type: String): ImageVector = when (type) {
    FeedbackTypes.Bug -> Icons.Outlined.BugReport
    FeedbackTypes.Suggestion -> Icons.Outlined.Lightbulb
    FeedbackTypes.Report -> Icons.Outlined.Flag
    FeedbackTypes.Account -> Icons.Outlined.Person
    else -> Icons.Outlined.MoreHoriz
}

/** 图片张数上限，与后端一致 */
private const val FeedbackImageLimit = 4

/** 内容字数上限，与后端一致 */
private const val FeedbackContentLimit = 2000

private val FormPadding = 16.dp
private val HeaderSize = 24.dp
private val RowMinHeight = 48.dp
private val ContentMinHeight = 140.dp
private val ContentFieldMinHeight = 118.dp
private val TileSize = 76.dp
