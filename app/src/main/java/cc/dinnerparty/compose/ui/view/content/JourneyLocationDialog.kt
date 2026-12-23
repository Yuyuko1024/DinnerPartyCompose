package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.api.model.JourneyCenter
import cc.dinnerparty.compose.api.model.JourneyCenterSources
import cc.dinnerparty.compose.data.model.AddressHit
import cc.dinnerparty.compose.data.repo.AmapRepo
import cc.dinnerparty.compose.ui.view.component.OverlayDialog
import cc.dinnerparty.compose.utils.LocationClient
import cc.dinnerparty.compose.utils.LocationFailure
import cc.dinnerparty.compose.utils.LocationResult
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.ItemDivider
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text
import kotlinx.coroutines.launch

/**
 * 大概在哪的选择弹窗 叠在写日记页之上
 * 手机端贴底可下拉关闭 平板端居中
 */
@Composable
fun JourneyLocationDialog(
    visible: Boolean,
    value: JourneyCenter?,
    onChange: (JourneyCenter?) -> Unit,
    onDismissRequest: () -> Unit,
) {
    OverlayDialog(visible = visible, onDismissRequest = onDismissRequest) {
        JourneyLocationPanel(
            value = value,
            onChange = onChange,
            onClose = onDismissRequest,
        )
    }
}

/** 弹窗内容 当前位置 搜索 地图选点三个入口 */
@Composable
internal fun JourneyLocationPanel(
    value: JourneyCenter?,
    onChange: (JourneyCenter?) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { AmapRepo(context) }
    val locator = remember { LocationClient(context) }
    val focus = LocalFocusManager.current

    DisposableEffect(Unit) {
        onDispose { locator.destroy() }
    }

    var query by remember { mutableStateOf("") }
    var mapOpen by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf<List<AddressHit>>(emptyList()) }
    var locating by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    /* 搜索失败统一按网络不可用提示 */
    fun showError() {
        errorText = context.getString(R.string.journey_error_network)
    }

    fun useCurrent() {
        if (locating) return
        locating = true
        errorText = null
        locator.requestOnce { result ->
            when (result) {
                is LocationResult.Success -> scope.launch {
                    val address = runCatching { repo.regeo(result.position) }.getOrDefault("")
                    locating = false
                    onChange(
                        JourneyCenter(
                            name = address,
                            lng = result.position.longitude,
                            lat = result.position.latitude,
                            source = JourneyCenterSources.Current,
                        )
                    )
                    onClose()
                }

                is LocationResult.Failure -> {
                    locating = false
                    errorText = context.getString(
                        if (result.reason == LocationFailure.PERMISSION) {
                            R.string.journey_location_permission
                        } else {
                            R.string.journey_location_failed
                        }
                    )
                }
            }
        }
    }

    fun search() {
        val keyword = query.trim()
        if (keyword.isEmpty() || searching) return
        focus.clearFocus()
        searching = true
        errorText = null
        scope.launch {
            try {
                hits = repo.search(keyword)
                searched = true
            } catch (error: Throwable) {
                showError()
            } finally {
                searching = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = LocationPanelMaxHeight)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.journey_location_title),
                modifier = Modifier.weight(1f),
                color = SaltTheme.colors.text,
                fontSize = 18.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .size(LocationHeaderSize)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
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

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.journey_location_hint),
            color = SaltTheme.colors.subText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )

        if (value != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(
                    R.string.journey_location_current,
                    journeyCenterLabel(value),
                ),
                color = SaltTheme.colors.text,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        OptionRow(
            label = stringResource(
                if (locating) R.string.journey_location_locating
                else R.string.journey_location_use_current
            ),
            enabled = !locating,
            onClick = ::useCurrent,
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(LocationRowMinHeight)
                    .clip(SaltTheme.shapes.small)
                    .border(1.dp, SaltTheme.colors.stroke, SaltTheme.shapes.small)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = {
                        query = it.take(SearchLimit)
                        errorText = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = SaltTheme.textStyles.main.copy(
                        color = SaltTheme.colors.text,
                        fontSize = 15.sp,
                    ),
                    singleLine = true,
                    cursorBrush = SolidColor(SaltTheme.colors.highlight),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier.fillMaxHeight(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.journey_location_search_hint),
                                    color = SaltTheme.colors.subText,
                                    fontSize = 15.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(
                    if (searching) R.string.journey_location_searching
                    else R.string.journey_location_search_action
                ),
                modifier = Modifier
                    .clip(SaltTheme.shapes.small)
                    .clickable(
                        enabled = !searching && query.isNotBlank(),
                        onClick = ::search,
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                color = if (!searching && query.isNotBlank()) {
                    SaltTheme.colors.highlight
                } else {
                    SaltTheme.colors.subText
                },
                fontSize = 14.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            )
        }

        if (searched && hits.isEmpty() && !searching) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.journey_location_empty),
                color = SaltTheme.colors.subText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }

        if (hits.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            AddressHitList(
                hits = hits,
                onPick = { hit ->
                    onChange(
                        JourneyCenter(
                            name = hit.name,
                            city = hit.city,
                            lng = hit.longitude,
                            lat = hit.latitude,
                            source = JourneyCenterSources.Search,
                        )
                    )
                    onClose()
                },
            )
        }

        errorText?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                color = SaltTheme.colors.error,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
        OptionRow(
            label = stringResource(R.string.journey_location_pick_map),
            enabled = true,
            onClick = { mapOpen = true },
        )

        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FooterButton(
                text = stringResource(R.string.journey_location_skip),
                modifier = Modifier.weight(1f),
                onClick = {
                    onChange(null)
                    onClose()
                },
            )
            FooterButton(
                text = stringResource(R.string.journey_action_cancel),
                modifier = Modifier.weight(1f),
                onClick = onClose,
            )
        }
    }

    JourneyMapPickDialog(
        visible = mapOpen,
        center = value,
        onPicked = { picked ->
            mapOpen = false
            onChange(picked)
            onClose()
        },
        onDismissRequest = { mapOpen = false },
    )
}

/** 搜索结果列表 */
@Composable
private fun AddressHitList(hits: List<AddressHit>, onPick: (AddressHit) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        hits.forEachIndexed { index, hit ->
            if (index > 0) ItemDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(hit) }
                    .padding(vertical = 10.dp),
            ) {
                Text(
                    text = hit.name,
                    color = SaltTheme.colors.text,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hit.address.isNotBlank()) {
                    Text(
                        text = hit.address,
                        color = SaltTheme.colors.subText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 带描边的整行按钮 */
@Composable
private fun OptionRow(label: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = SaltTheme.shapes.small
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = LocationRowMinHeight)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            color = if (enabled) SaltTheme.colors.text else SaltTheme.colors.subText,
            fontSize = 15.sp,
        )
    }
}

/** 底部并排按钮 */
@Composable
private fun FooterButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = SaltTheme.shapes.small
    Box(
        modifier = modifier
            .heightIn(min = LocationRowMinHeight)
            .clip(shape)
            .border(1.dp, SaltTheme.colors.stroke, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = SaltTheme.colors.text, fontSize = 15.sp)
    }
}

/** 搜索词上限 与 web 的 maxLength 一致 */
private const val SearchLimit = 60

private val LocationPanelMaxHeight = 560.dp
private val LocationHeaderSize = 24.dp
private val LocationRowMinHeight = 48.dp
