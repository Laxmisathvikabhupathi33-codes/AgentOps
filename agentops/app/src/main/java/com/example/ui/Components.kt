package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChartDataSeries
import com.example.model.GraphNodeSpec
import com.example.model.WorkflowGraphSpec
import com.example.model.WorkflowRecord
import com.example.ui.theme.Amber500
import com.example.ui.theme.Cyan500
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Indigo500
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.Rose500

@Composable
fun StatusPill(
    status: String,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when (status.uppercase()) {
        "COMPLETED", "APPROVED", "INDEXED" -> Emerald500.copy(alpha = 0.16f) to Emerald500
        "RUNNING", "PROCESSING" -> Indigo500.copy(alpha = 0.18f) to Indigo500
        "AWAITING_APPROVAL", "PENDING", "PAUSED", "MEDIUM" -> Amber500.copy(alpha = 0.18f) to Amber500
        "FAILED", "REJECTED", "HIGH", "CRITICAL" -> Rose500.copy(alpha = 0.18f) to Rose500
        else -> Cyan500.copy(alpha = 0.16f) to Cyan500
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Text(
            text = status.replace("_", " "),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MetricKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val baseMod = modifier
        .clip(RoundedCornerShape(16.dp))
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
    val clickMod = if (onClick != null) baseMod.clickable(onClick = onClick) else baseMod

    Column(
        modifier = clickMod.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BarComparisonChart(
    series: ChartDataSeries,
    modifier: Modifier = Modifier,
) {
    val maxVal = series.bars.flatMap { listOfNotNull(it.value, it.comparisonValue) }
        .maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            Text(text = series.title, style = MaterialTheme.typography.titleMedium)
            if (series.subtitle.isNotBlank()) {
                Text(
                    text = series.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (series.bars.any { it.comparisonValue != null }) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(color = Indigo500, label = "Current Period")
                LegendDot(color = Cyan500.copy(alpha = 0.65f), label = "Prior Period")
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            series.bars.forEach { bar ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val formatted = if (bar.unit == "$") {
                            "$${String.format("%,.0f", bar.value)}"
                        } else {
                            "${String.format("%.0f", bar.value)}${bar.unit}"
                        }
                        Text(
                            text = formatted,
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    val primaryRatio = (bar.value / maxVal).toFloat().coerceIn(0.04f, 1f)
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (bar.comparisonValue != null) 18.dp else 10.dp)
                    ) {
                        val barH = if (bar.comparisonValue != null) 7.dp.toPx() else size.height
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset.Zero,
                            size = Size(size.width, barH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        drawRoundRect(
                            color = Indigo500,
                            topLeft = Offset.Zero,
                            size = Size(size.width * primaryRatio, barH),
                            cornerRadius = CornerRadius(6f, 6f),
                        )
                        bar.comparisonValue?.let { prev ->
                            val prevRatio = (prev / maxVal).toFloat().coerceIn(0.04f, 1f)
                            val y2 = barH + 4.dp.toPx()
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(0f, y2),
                                size = Size(size.width, barH),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                            drawRoundRect(
                                color = Cyan500.copy(alpha = 0.72f),
                                topLeft = Offset(0f, y2),
                                size = Size(size.width * prevRatio, barH),
                                cornerRadius = CornerRadius(6f, 6f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun WorkflowNodeGraphCanvas(
    workflow: WorkflowRecord?,
    selectedNodeId: String?,
    onSelectNode: (GraphNodeSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha",
    )

    val nodes = WorkflowGraphSpec.nodes
    val edges = WorkflowGraphSpec.edges
    val activeId = workflow?.activeNode
    val completed = workflow?.completedNodes.orEmpty().toSet()
    val failed = workflow?.failedNodes.orEmpty().toSet()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val outlineColor = MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(430.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, outlineColor, RoundedCornerShape(18.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(nodes) {
                    detectTapGestures { tapOffset ->
                        val padX = 56.dp.toPx()
                        val padY = 44.dp.toPx()
                        val usableW = (size.width - padX * 2).coerceAtLeast(1f)
                        val usableH = (size.height - padY * 2).coerceAtLeast(1f)
                        val maxLayer = 5f
                        val tapped = nodes.minByOrNull { node ->
                            val cx = padX + usableW * node.lane
                            val cy = padY + usableH * (node.layer / maxLayer)
                            (tapOffset - Offset(cx, cy)).getDistance()
                        }
                        if (tapped != null) {
                            val cx = padX + usableW * tapped.lane
                            val cy = padY + usableH * (tapped.layer / maxLayer)
                            if ((tapOffset - Offset(cx, cy)).getDistance() <= 54.dp.toPx()) {
                                onSelectNode(tapped)
                            }
                        }
                    }
                }
        ) {
            val padX = 56.dp.toPx()
            val padY = 44.dp.toPx()
            val usableW = (size.width - padX * 2).coerceAtLeast(1f)
            val usableH = (size.height - padY * 2).coerceAtLeast(1f)
            val maxLayer = 5f

            val centers = nodes.associate { node ->
                node.id to Offset(
                    x = padX + usableW * node.lane,
                    y = padY + usableH * (node.layer / maxLayer),
                )
            }

            // Draw graph edges first
            edges.forEach { edge ->
                val start = centers[edge.from] ?: return@forEach
                val end = centers[edge.to] ?: return@forEach
                val traversed = edge.from in completed && (edge.to in completed || edge.to == activeId)
                val edgeColor = when {
                    edge.to in failed -> Rose500.copy(alpha = 0.7f)
                    traversed -> Emerald500.copy(alpha = 0.85f)
                    edge.isConditional -> Indigo500.copy(alpha = 0.32f)
                    else -> outlineColor
                }
                drawLine(
                    color = edgeColor,
                    start = start,
                    end = end,
                    strokeWidth = if (traversed) 3.dp.toPx() else 1.6.dp.toPx(),
                    pathEffect = if (edge.isConditional && !traversed) {
                        PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    } else null,
                )
            }

            // Draw node capsules
            val nodeW = 74.dp.toPx()
            val nodeH = 34.dp.toPx()
            nodes.forEach { node ->
                val center = centers[node.id] ?: return@forEach
                val isSelected = node.id == selectedNodeId
                val isActive = workflow != null && node.id == activeId && workflow.status in setOf("RUNNING", "AWAITING_APPROVAL")
                val isCompleted = node.id in completed
                val isFailed = node.id in failed

                val accent = when {
                    isFailed -> Rose500
                    isActive && node.isInterruptGate -> Amber500
                    isActive -> Indigo500
                    isCompleted -> Emerald500
                    node.isInterruptGate -> Amber500.copy(alpha = 0.65f)
                    else -> outlineColor
                }

                if (isActive) {
                    drawRoundRect(
                        color = accent.copy(alpha = pulseAlpha * 0.35f),
                        topLeft = Offset(center.x - nodeW / 2 - 5.dp.toPx(), center.y - nodeH / 2 - 5.dp.toPx()),
                        size = Size(nodeW + 10.dp.toPx(), nodeH + 10.dp.toPx()),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    )
                }

                drawRoundRect(
                    color = surfaceColor,
                    topLeft = Offset(center.x - nodeW / 2, center.y - nodeH / 2),
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                )
                drawRoundRect(
                    color = if (isSelected) Cyan500 else accent,
                    topLeft = Offset(center.x - nodeW / 2, center.y - nodeH / 2),
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = if (isSelected || isActive) 2.5.dp.toPx() else 1.5.dp.toPx()),
                )
            }
        }

        // Overlay crisp node labels positioned proportionally
        Box(modifier = Modifier.fillMaxSize()) {
            androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val padX = 56.dp
                val padY = 44.dp
                val usableW = (maxWidth - padX * 2).coerceAtLeast(1.dp)
                val usableH = (maxHeight - padY * 2).coerceAtLeast(1.dp)

                nodes.forEach { node ->
                    val cx = padX + usableW * node.lane
                    val cy = padY + usableH * (node.layer / 5f)
                    val isDone = node.id in completed
                    val isActive = node.id == activeId
                    val isFailed = node.id in failed
                    val labelColor = when {
                        isFailed -> Rose500
                        isActive -> Indigo500
                        isDone -> Emerald500
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Box(
                        modifier = Modifier
                            .padding(start = (cx - 37.dp).coerceAtLeast(0.dp), top = (cy - 17.dp).coerceAtLeast(0.dp))
                            .size(width = 74.dp, height = 34.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = node.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
