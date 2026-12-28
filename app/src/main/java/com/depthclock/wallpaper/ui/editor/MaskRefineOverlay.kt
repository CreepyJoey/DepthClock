package com.depthclock.wallpaper.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.depthclock.wallpaper.ui.theme.AccentCyan
import com.depthclock.wallpaper.ui.theme.GlassCard
import com.depthclock.wallpaper.ui.theme.GlassChip
import com.depthclock.wallpaper.ui.theme.GlassSliderRow
import com.depthclock.wallpaper.ui.theme.TextPrimary

/**
 * Interactive brush/eraser overlay allowing the user to touch up the AI foreground cutout mask.
 * Cyan strokes mark Foreground (occludes clock); Rose strokes erase back to Background (behind clock).
 */
@Composable
fun MaskRefineOverlay(
    onApplyStrokes: (List<MaskStroke>) -> Unit,
    onCancel: () -> Unit
) {
    var paintForeground by remember { mutableStateOf(true) }
    var brushSize by remember { mutableFloatStateOf(0.055f) }
    val completedStrokes = remember { mutableStateListOf<MaskStroke>() }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Drawing surface over the live preview
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(paintForeground, brushSize) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val w = size.width.coerceAtLeast(1).toFloat()
                            val h = size.height.coerceAtLeast(1).toFloat()
                            activePoints = listOf((offset.x / w).coerceIn(0f, 1f) to (offset.y / h).coerceIn(0f, 1f))
                        },
                        onDrag = { change, _ ->
                            val w = size.width.coerceAtLeast(1).toFloat()
                            val h = size.height.coerceAtLeast(1).toFloat()
                            val pt = (change.position.x / w).coerceIn(0f, 1f) to (change.position.y / h).coerceIn(0f, 1f)
                            activePoints = activePoints + pt
                        },
                        onDragEnd = {
                            if (activePoints.isNotEmpty()) {
                                completedStrokes.add(
                                    MaskStroke(
                                        points = activePoints,
                                        radiusNormalized = brushSize,
                                        isForeground = paintForeground
                                    )
                                )
                                activePoints = emptyList()
                            }
                        }
                    )
                }
        ) {
            val all = completedStrokes + if (activePoints.isNotEmpty()) {
                listOf(MaskStroke(activePoints, brushSize, paintForeground))
            } else emptyList()

            val minDim = minOf(size.width, size.height)
            for (stroke in all) {
                val color = if (stroke.isForeground) Color(0x8838BDF8) else Color(0x88F43F5E)
                val pxRadius = stroke.radiusNormalized * minDim * 2f
                if (stroke.points.size == 1) {
                    val (nx, ny) = stroke.points.first()
                    drawCircle(color = color, radius = pxRadius * 0.5f, center = Offset(nx * size.width, ny * size.height))
                } else if (stroke.points.size > 1) {
                    val path = Path().apply {
                        val (sx, sy) = stroke.points.first()
                        moveTo(sx * size.width, sy * size.height)
                        for (i in 1 until stroke.points.size) {
                            val (px, py) = stroke.points[i]
                            lineTo(px * size.width, py * size.height)
                        }
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = pxRadius, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Top instructional pill
        GlassCard(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        ) {
            Text(
                text = if (paintForeground) "Paint over subject to keep it IN FRONT of the clock"
                else "Erase areas to push them BEHIND the clock",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        // Bottom controls
        GlassCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(14.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassChip(
                        label = "Foreground (Keep)",
                        selected = paintForeground,
                        onClick = { paintForeground = true },
                        modifier = Modifier.weight(1f)
                    )
                    GlassChip(
                        label = "Background (Erase)",
                        selected = !paintForeground,
                        onClick = { paintForeground = false },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))
                GlassSliderRow(
                    label = "Brush Size",
                    value = brushSize,
                    valueRange = 0.015f..0.14f,
                    onValueChange = { brushSize = it },
                    valueText = "${(brushSize * 1000).toInt()}px"
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancel", color = TextPrimary)
                    }
                    Button(
                        onClick = { onApplyStrokes(completedStrokes.toList()) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color(0xFF041320))
                    ) {
                        Text("Apply Mask", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
