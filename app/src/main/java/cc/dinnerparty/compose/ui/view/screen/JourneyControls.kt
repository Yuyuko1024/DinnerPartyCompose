package cc.dinnerparty.compose.ui.view.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.dinnerparty.compose.R
import com.moriafly.salt.ui.SaltTheme

@Composable
internal fun JourneyHeader(
    title: String,
    onBack: (() -> Unit)?,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(SaltTheme.colors.subBackground)
                .clickable(enabled = onBack != null, role = Role.Button) { onBack?.invoke() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.journey_compose_back),
                tint = SaltTheme.colors.text)
        }
        Column(Modifier.align(Alignment.Center).padding(horizontal = 76.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = SaltTheme.colors.text,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, fontSize = 12.sp, lineHeight = 16.sp, color = SaltTheme.colors.subText,
                    textAlign = TextAlign.Center)
            }
        }
        Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
    }
    HorizontalDivider(color = SaltTheme.colors.stroke, thickness = 0.5.dp)
}

@Composable
internal fun JourneyBadge(label: String, tone: Color) {
    Text(
        text = label,
        modifier = Modifier.background(tone.copy(alpha = 0.08f), CircleShape)
            .border(1.dp, tone.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 2.dp),
        color = tone,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
internal fun JourneyTextAction(
    label: String,
    enabled: Boolean = true,
    color: Color = SaltTheme.colors.highlight,
    onClick: () -> Unit,
) {
    Box(
        Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).clip(SaltTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) color else SaltTheme.colors.subText,
            fontWeight = FontWeight.Medium, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun JourneyButton(
    label: String,
    enabled: Boolean = true,
    filled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = SaltTheme.colors
    val background = when {
        !filled -> colors.subBackground
        !enabled -> colors.highlight.copy(alpha = 0.30f)
        else -> colors.highlight
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(CircleShape).background(background)
            .then(if (filled) Modifier else Modifier.border(1.dp, colors.stroke, CircleShape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
            color = when {
                !enabled -> colors.subText
                filled -> colors.onHighlight
                else -> colors.text
            })
    }
}
