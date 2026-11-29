package com.shasant.androp.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shasant.androp.model.IncomingOffer
import com.shasant.androp.ui.theme.AndropColors
import com.shasant.androp.util.NetworkHelper

/**
 * Apple AirDrop-inspired concentric blue radar icon.
 */
@Composable
fun AirDropRadarIcon(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animated: Boolean = false
) {
    val pulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "radar")
        val value by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "radarAlpha"
        )
        value
    } else {
        1f
    }

    Canvas(modifier = modifier.size(size)) {
        val strokePx = this.size.minDimension * 0.075f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radii = listOf(
            this.size.minDimension * 0.44f to AndropColors.AirDropBlue.copy(alpha = 0.85f * pulse),
            this.size.minDimension * 0.30f to AndropColors.AirDropBlueBright.copy(alpha = 0.95f),
            this.size.minDimension * 0.16f to Color(0xFF5EB0FF)
        )

        radii.forEach { (r, color) ->
            drawArc(
                color = color,
                startAngle = 128f,
                sweepAngle = 284f,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        drawCircle(
            color = AndropColors.AirDropBlueBright,
            radius = strokePx * 0.85f,
            center = center
        )
    }
}

/**
 * Dynamic Island-style Obsidian AirDrop Incoming Transfer Card
 * modeled directly after the user's reference screenshot.
 */
@Composable
fun IncomingAirDropCard(
    offer: IncomingOffer,
    onDecline: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewBitmap = remember(offer.previewBase64) {
        offer.previewBase64?.let { b64 ->
            runCatching {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(AndropColors.IslandSurface)
            .border(1.dp, AndropColors.HairlineStrong, RoundedCornerShape(32.dp))
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Radar icon + sender avatar badge (matching the reference image)
                Box(modifier = Modifier.size(52.dp)) {
                    AirDropRadarIcon(size = 46.dp, animated = true)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(AndropColors.SurfaceElevated)
                            .border(1.5.dp, AndropColors.IslandSurface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = offer.senderName.firstOrNull()?.uppercase() ?: "i",
                            color = AndropColors.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Androp",
                    color = AndropColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = offer.summaryText(),
                    color = AndropColors.TextSecondary,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = NetworkHelper.formatBytes(offer.totalBytes),
                    color = AndropColors.AcceptPillText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Rounded photo/file preview on the right
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(AndropColors.SurfaceElevated)
                    .border(1.dp, AndropColors.Hairline, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Incoming preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = AndropColors.AirDropBlueBright,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${offer.files.size} file${if (offer.files.size == 1) "" else "s"}",
                            color = AndropColors.TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Decline & Accept full-width pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(AndropColors.DeclinePillBg)
                    .clickable(onClick = onDecline),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Decline",
                    color = AndropColors.DeclinePillText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(CircleShape)
                    .background(AndropColors.AcceptPillBg)
                    .border(1.dp, AndropColors.AcceptPillBorder, CircleShape)
                    .clickable(onClick = onAccept),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Accept",
                    color = AndropColors.AcceptPillText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
