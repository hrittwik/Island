package dev.rik.island.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.rik.island.overlay.IslandController
import dev.rik.island.overlay.IslandDimens
import dev.rik.island.overlay.IslandUiState

private const val REDACTED_TEXT = "New notification"

@Composable
internal fun BannerContent(banner: IslandUiState.Banner, dimens: IslandDimens, controller: IslandController) {
    val notification = banner.notification
    val icon = remember(notification.icon, banner.redacted) {
        notification.icon?.takeUnless { banner.redacted }?.asImageBitmap()
    }
    val title = if (banner.redacted) notification.appName else notification.title
    val text = if (banner.redacted) REDACTED_TEXT else notification.text

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        CameraRow(dimens) {
            Text(
                notification.appName,
                Modifier.weight(1f),
                color = IslandColors.Secondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(dimens.cameraClearance))
            Text("now", Modifier.weight(1f), color = IslandColors.Secondary, fontSize = 12.sp, textAlign = TextAlign.End)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Image(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text,
                    color = IslandColors.Secondary,
                    fontSize = 14.sp,
                    maxLines = if (banner.expanded) 4 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (banner.expanded) {
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                PillButton("Dismiss") { controller.dismiss(notification) }
                PillButton("Open") { controller.open(notification) }
            }
        }
    }
}

/** The strip level with the camera: content goes left and right of the hole, never under it. */
@Composable
internal fun CameraRow(dimens: IslandDimens, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(dimens.compactHeight),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(IslandColors.ButtonFill)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
