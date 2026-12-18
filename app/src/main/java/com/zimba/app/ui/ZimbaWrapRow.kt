package com.zimba.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Stable wrap-row replacement for FlowRow.
 * Avoids binary signature mismatches (NoSuchMethodError) across Compose Foundation versions.
 */
@Composable
fun ZimbaWrapRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 4.dp,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val hSpacePx = horizontalSpacing.roundToPx()
        val vSpacePx = verticalSpacing.roundToPx()
        val maxRowWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)

        val rows = mutableListOf<MutableList<Placeable>>()
        val rowWidths = mutableListOf<Int>()
        val rowHeights = mutableListOf<Int>()

        var currentRow = mutableListOf<Placeable>()
        var currentWidth = 0
        var currentHeight = 0

        measurables.forEach { measurable ->
            val placeable = measurable.measure(childConstraints)
            val neededWidth = if (currentRow.isEmpty()) {
                placeable.width
            } else {
                currentWidth + hSpacePx + placeable.width
            }
            if (currentRow.isNotEmpty() && neededWidth > maxRowWidth) {
                rows.add(currentRow)
                rowWidths.add(currentWidth)
                rowHeights.add(currentHeight)
                currentRow = mutableListOf()
                currentWidth = 0
                currentHeight = 0
            }
            if (currentRow.isNotEmpty()) {
                currentWidth += hSpacePx
            }
            currentRow.add(placeable)
            currentWidth += placeable.width
            if (placeable.height > currentHeight) {
                currentHeight = placeable.height
            }
        }

        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
            rowWidths.add(currentWidth)
            rowHeights.add(currentHeight)
        }

        val contentWidth = (rowWidths.maxOrNull() ?: 0)
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        val totalHeight = if (rows.isEmpty()) {
            constraints.minHeight
        } else {
            val sumHeights = rowHeights.sum() + vSpacePx * (rows.size - 1)
            sumHeights.coerceIn(constraints.minHeight, constraints.maxHeight)
        }

        layout(contentWidth, totalHeight) {
            var y = 0
            rows.forEachIndexed { rowIndex, row ->
                var x = 0
                val rowHeight = rowHeights[rowIndex]
                row.forEach { placeable ->
                    val offsetY = (rowHeight - placeable.height) / 2
                    placeable.placeRelative(x, y + offsetY)
                    x += placeable.width + hSpacePx
                }
                y += rowHeight + vSpacePx
            }
        }
    }
}
