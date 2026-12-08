package cc.dinnerparty.compose.ui.view.content

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Share
import cc.dinnerparty.compose.R
import cc.dinnerparty.compose.data.model.tierOf
import com.moriafly.salt.ui.Icon
import com.moriafly.salt.ui.SaltTheme
import com.moriafly.salt.ui.Text

/** 地点卡片二级菜单的一项 */
class PlaceMenuItem(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
)

/**
 * 二级菜单的行项 与 web 卡片的「更多」一致：
 * 详情与图片 分享 编辑 我的评价 修改记录 举报
 * 外部地点给的是添加
 */
@Composable
internal fun placeCardMenuItems(ops: PlaceCardOps): List<PlaceMenuItem> = buildList {
    add(
        PlaceMenuItem(
            icon = Icons.Outlined.Info,
            label = stringResource(R.string.place_action_details),
            onClick = ops.menu.onDetails
        )
    )
    add(
        PlaceMenuItem(
            icon = Icons.Outlined.Share,
            label = stringResource(R.string.place_action_share),
            onClick = ops.menu.onShare
        )
    )
    if (ops.flags.canEdit) {
        add(
            PlaceMenuItem(
                icon = Icons.Outlined.Edit,
                label = stringResource(R.string.place_action_edit),
                onClick = ops.actions.onEdit
            )
        )
    }
    if (ops.flags.external) {
        add(
            PlaceMenuItem(
                icon = Icons.Outlined.Add,
                label = stringResource(R.string.action_add),
                onClick = ops.actions.onAdd
            )
        )
    }
    val mineScore = ops.rating.state.data?.mine?.score
    val mineTier = mineScore?.let(::tierOf)
    add(
        PlaceMenuItem(
            icon = mineTier?.let(::ratingTierIcon) ?: Icons.Outlined.RateReview,
            label = mineTier?.let { stringResource(R.string.place_rating_menu_mine, ratingTierLabel(it).orEmpty()) }
                ?: stringResource(R.string.rating_action_rate),
            onClick = ops.menu.onRating
        )
    )
    // 修改记录：web 侧是 `isAdmin &&`（MapUI.jsx:2195），且提示写明「仅管理员可查看」
    // （map:editEvidence.notice）。原生改动记录接口与面板都还没接，管理员点进来只会弹「尚未接入」，
    // 属于死入口，先停用；接好后连同注释一起恢复。
    // if (ops.flags.canManageComments) {
    //     add(
    //         PlaceMenuItem(
    //             icon = Icons.Outlined.History,
    //             label = stringResource(R.string.place_action_history),
    //             onClick = ops.menu.onHistory
    //         )
    //     )
    // }
    // 举报只对站内地点开放：web 的 canReportPlace 要求 place.id 存在（MapUI.jsx:453），
    // 高德临时点没有编号，举报内容也就无从核对
    if (!ops.flags.external) {
        add(
            PlaceMenuItem(
                icon = Icons.Outlined.Flag,
                label = stringResource(R.string.place_action_report),
                onClick = ops.menu.onReport
            )
        )
    }
}

/**
 * 二级菜单内容
 * 行项点击后先关闭菜单再执行动作
 */
@Composable
internal fun PlaceCardMenuContent(
    title: String,
    items: List<PlaceMenuItem>,
    onDismiss: () -> Unit,
    showClose: Boolean = false,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = SaltTheme.colors.subText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showClose) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = SaltTheme.colors.subText
                    )
                }
            }
        }
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .clip(SaltTheme.shapes.small)
                    .clickable {
                        onDismiss()
                        item.onClick()
                    }
                    .padding(horizontal = 12.dp)
                    .heightIn(min = MenuRowMinHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = SaltTheme.colors.subText
                )
                Text(
                    text = item.label,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .weight(1f),
                    color = SaltTheme.colors.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val MenuRowMinHeight = 48.dp
