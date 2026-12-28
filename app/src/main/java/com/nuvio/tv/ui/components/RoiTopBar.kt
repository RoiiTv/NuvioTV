package com.nuvio.tv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.nuvio.tv.DrawerItem

private val RoiViolet = Color(0xFF8E52C4)
private val RoiFocusRing = Color(0xFFA975DB)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RoiTopBar(
    drawerItems: List<DrawerItem>,
    selectedDrawerRoute: String?,
    drawerItemFocusRequesters: Map<String, FocusRequester>,
    onDrawerItemClick: (String) -> Unit,
    onMoveFocusDown: () -> Unit,
    activeProfileName: String,
    activeProfileColorHex: String,
    activeProfileAvatarImageUrl: String?,
    showProfileSelector: Boolean,
    onSwitchProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xD90E0A1B),
                        Color(0x730E0A1B),
                        Color.Transparent
                    )
                )
            )
            .padding(start = 36.dp, end = 36.dp, bottom = 10.dp)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                    onMoveFocusDown()
                    true
                } else {
                    false
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BrandWordmark(modifier = Modifier.padding(end = 16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            drawerItems.forEach { item ->
                val isSelected = item.route == selectedDrawerRoute
                val requester = drawerItemFocusRequesters[item.route]
                RoiTopBarTab(
                    label = item.label,
                    isSelected = isSelected,
                    modifier = if (requester != null) Modifier.focusRequester(requester) else Modifier,
                    onClick = { onDrawerItemClick(item.route) }
                )
            }
        }

        if (showProfileSelector && activeProfileName.isNotEmpty()) {
            Surface(
                onClick = onSwitchProfile,
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    focusedContainerColor = RoiViolet.copy(alpha = 0.35f)
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = Border(BorderStroke(2.dp, RoiFocusRing), shape = RoundedCornerShape(12.dp))
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
                modifier = Modifier.semantics {
                    role = Role.Button
                    contentDescription = activeProfileName
                }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ProfileAvatarCircle(
                        name = activeProfileName,
                        colorHex = activeProfileColorHex,
                        size = 34.dp,
                        avatarImageUrl = activeProfileAvatarImageUrl,
                        imageCrossfade = false
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.width(40.dp))
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun RoiTopBarTab(
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            role = Role.Tab
            selected = isSelected
            contentDescription = label
        },
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) RoiViolet.copy(alpha = 0.30f) else Color.Transparent,
            focusedContainerColor = RoiViolet.copy(alpha = 0.58f),
            contentColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.80f),
            focusedContentColor = Color.White
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isSelected) Border(BorderStroke(1.dp, RoiFocusRing.copy(alpha = 0.45f)), shape = shape) else Border.None,
            focusedBorder = Border(BorderStroke(1.5.dp, RoiFocusRing), shape = shape)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.65f),
                        blurRadius = 8f
                    )
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
