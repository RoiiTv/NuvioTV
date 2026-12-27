package com.nuvio.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.tv.material3.ExperimentalTvMaterial3Api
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
    // Fully transparent top bar — no full-width dark strip or cloud behind the row
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .background(Color.Transparent)
            .padding(horizontal = 36.dp)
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
            var isProfileFocused by remember { mutableStateOf(false) }
            val borderColor by animateColorAsState(
                targetValue = if (isProfileFocused) RoiFocusRing else Color.Transparent,
                animationSpec = tween(150),
                label = "roiProfileBorder"
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .border(
                        border = BorderStroke(2.dp, borderColor),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .background(
                        if (isProfileFocused) RoiViolet.copy(alpha = 0.28f) else Color.Transparent
                    )
                    .onFocusChanged { isProfileFocused = it.hasFocus }
                    .clickable(onClick = onSwitchProfile)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = activeProfileName
                    },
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
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)

    val glowAlpha by animateFloatAsState(
        targetValue = when {
            isFocused -> 0.42f
            isSelected -> 0.26f
            else -> 0f
        },
        animationSpec = tween(160),
        label = "roiTabGlowAlpha"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) RoiFocusRing.copy(alpha = 0.75f) else Color.Transparent,
        animationSpec = tween(150),
        label = "roiTabBorder"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isFocused || isSelected -> Color.White
            else -> Color.White.copy(alpha = 0.78f)
        },
        animationSpec = tween(140),
        label = "roiTabText"
    )

    val cloudBrush = remember(glowAlpha) {
        Brush.radialGradient(
            colors = listOf(
                RoiFocusRing.copy(alpha = glowAlpha),
                RoiViolet.copy(alpha = glowAlpha * 0.55f),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush = cloudBrush, shape = shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .onFocusChanged { isFocused = it.hasFocus }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp)
            .semantics {
                role = Role.Tab
                selected = isSelected
                contentDescription = label
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            style = TextStyle(
                fontSize = 15.sp,
                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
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
