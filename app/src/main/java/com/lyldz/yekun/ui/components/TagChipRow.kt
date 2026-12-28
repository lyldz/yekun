package com.lyldz.yekun.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lyldz.yekun.domain.Tag
import com.lyldz.yekun.ui.theme.YekunTheme

@Composable
fun TagChipRow(
    tags: List<Tag>,
    selectedTagId: Long?,
    hapticsEnabled: Boolean,
    onTagSelected: (Long) -> Unit,
    onAddTagClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = YekunTheme.colors
    val haptic = LocalHapticFeedback.current

    LazyRow(
        modifier = modifier.selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(items = tags, key = { it.id }) { tag ->
            val isSelected = tag.id == selectedTagId
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.chipSelectedBg else colors.chipUnselectedBg,
                label = "tagChipBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.chipSelectedFg else colors.chipUnselectedFg,
                label = "tagChipFg"
            )
            val dotColor = Color(tag.colorHex)

            // U-08/U-09: 38 dp görsel çip korunur, 48 dp hedef + seçili durum semantiği.
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(50))
                    .selectable(
                        selected = isSelected,
                        role = Role.RadioButton,
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onTagSelected(tag.id)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(bg)
                        .then(
                            if (!isSelected && colors.isOled) {
                                Modifier.border(1.dp, colors.subtleBorder, RoundedCornerShape(19.dp))
                            } else {
                                Modifier
                            }
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) fg else dotColor)
                    )
                    Text(
                        text = tag.name,
                        color = fg,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        item(key = "__add_tag__") {
            // U-08: 38 dp görsel daire korunur, 48 dp tıklama hedefi.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        if (hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onAddTagClick()
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.chipUnselectedBg)
                        .border(1.dp, colors.subtleBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Özel etiket ekle",
                        tint = colors.chipUnselectedFg,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
