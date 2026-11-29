package com.shasant.androp.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shasant.androp.model.ActiveTransfer
import com.shasant.androp.model.IncomingOffer
import com.shasant.androp.model.OutgoingFile
import com.shasant.androp.model.TransferMode
import com.shasant.androp.model.TransferRecord
import com.shasant.androp.ui.components.AirDropRadarIcon
import com.shasant.androp.ui.components.IncomingAirDropCard
import com.shasant.androp.ui.theme.AndropColors
import com.shasant.androp.util.LocalEndpoint
import com.shasant.androp.util.NetworkHelper
import com.shasant.androp.util.QrGenerator

@Composable
fun AndropScreen(
    deviceName: String,
    mode: TransferMode,
    endpoint: LocalEndpoint?,
    port: Int,
    pendingOffer: IncomingOffer?,
    activeTransfer: ActiveTransfer?,
    outgoingFiles: List<OutgoingFile>,
    history: List<TransferRecord>,
    onModeChange: (TransferMode) -> Unit,
    onRefreshNetwork: () -> Unit,
    onPickPhotos: () -> Unit,
    onPickFiles: () -> Unit,
    onRemoveOutgoing: (String) -> Unit,
    onClearOutgoing: () -> Unit,
    onAcceptOffer: (String) -> Unit,
    onDeclineOffer: (String) -> Unit
) {
    val context = LocalContext.current
    val url = endpoint?.let { "http://${it.ipAddress}:$port" }
    val qrBitmap = remember(url) { url?.let { QrGenerator.generate(it, 600)?.asImageBitmap() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AndropColors.ObsidianBg)
    ) {
        // Subtle single-hue Apple Blue ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AndropColors.AirDropBlue.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Brand Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AirDropRadarIcon(size = 38.dp, animated = endpoint != null)
                    Column {
                        Text(
                            text = "Androp",
                            color = AndropColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = deviceName,
                            color = AndropColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                // Live network badge pill
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (endpoint != null) AndropColors.Positive.copy(alpha = 0.13f)
                            else AndropColors.Warning.copy(alpha = 0.14f)
                        )
                        .border(
                            1.dp,
                            if (endpoint != null) AndropColors.Positive.copy(alpha = 0.30f)
                            else AndropColors.Warning.copy(alpha = 0.30f),
                            CircleShape
                        )
                        .clickable(onClick = onRefreshNetwork)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (endpoint != null) AndropColors.Positive else AndropColors.Warning)
                    )
                    Text(
                        text = when {
                            endpoint == null -> "No Wi-Fi"
                            endpoint.isHotspot -> "Hotspot"
                            else -> "Wi-Fi Ready"
                        },
                        color = if (endpoint != null) AndropColors.Positive else AndropColors.Warning,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Dynamic Island-style Incoming Transfer Card (pops up when iPhone taps Send)
            AnimatedVisibility(
                visible = pendingOffer != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                pendingOffer?.let { offer ->
                    IncomingAirDropCard(
                        offer = offer,
                        onDecline = { onDeclineOffer(offer.id) },
                        onAccept = { onAcceptOffer(offer.id) }
                    )
                }
            }

            // Active Transfer Progress Card
            AnimatedVisibility(visible = activeTransfer != null) {
                activeTransfer?.let { tx ->
                    ActiveTransferCard(transfer = tx)
                }
            }

            // Floating Pill Segmented Control (Receive | Send)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(AndropColors.SurfaceCard)
                    .border(1.dp, AndropColors.Hairline, CircleShape)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModePill(
                    label = "Receive from iPhone",
                    selected = mode == TransferMode.RECEIVE,
                    onClick = { onModeChange(TransferMode.RECEIVE) },
                    modifier = Modifier.weight(1f)
                )
                ModePill(
                    label = "Send to iPhone",
                    selected = mode == TransferMode.SEND,
                    onClick = { onModeChange(TransferMode.SEND) },
                    modifier = Modifier.weight(1f)
                )
            }

            // Send Mode: Pick Photos / Files card
            if (mode == TransferMode.SEND) {
                SendPickerCard(
                    outgoingFiles = outgoingFiles,
                    onPickPhotos = onPickPhotos,
                    onPickFiles = onPickFiles,
                    onRemoveOutgoing = onRemoveOutgoing,
                    onClearOutgoing = onClearOutgoing
                )
            }

            // QR & Local Connection Card
            ConnectionQrCard(
                mode = mode,
                url = url,
                qrBitmap = qrBitmap,
                onRefreshNetwork = onRefreshNetwork,
                onCopyUrl = { link ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Androp URL", link))
                    Toast.makeText(context, "Copied link", Toast.LENGTH_SHORT).show()
                },
                onOpenHotspotSettings = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                    }
                }
            )

            // Transfer History
            if (history.isNotEmpty()) {
                HistoryCard(history = history)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(if (selected) AndropColors.AcceptPillBg else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, AndropColors.AcceptPillBorder, CircleShape)
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) AndropColors.AcceptPillText else AndropColors.TextSecondary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ActiveTransferCard(transfer: ActiveTransfer) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AndropColors.SurfaceCard)
            .border(1.dp, AndropColors.AcceptPillBorder, RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (transfer.direction == TransferMode.RECEIVE)
                    "Receiving ${transfer.fileIndex}/${transfer.totalFiles}"
                else "Sending to iPhone",
                color = AndropColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${(transfer.progress * 100).toInt()}% · ${NetworkHelper.formatSpeed(transfer.speedBytesPerSec)}",
                color = AndropColors.AcceptPillText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = transfer.fileName,
            color = AndropColors.TextSecondary,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { transfer.progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = AndropColors.AirDropBlueBright,
            trackColor = Color(0x1AFFFFFF)
        )
    }
}

@Composable
private fun SendPickerCard(
    outgoingFiles: List<OutgoingFile>,
    onPickPhotos: () -> Unit,
    onPickFiles: () -> Unit,
    onRemoveOutgoing: (String) -> Unit,
    onClearOutgoing: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AndropColors.SurfaceCard)
            .border(1.dp, AndropColors.Hairline, RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Files to Share",
                color = AndropColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (outgoingFiles.isNotEmpty()) {
                Text(
                    text = "Clear all",
                    color = AndropColors.AcceptPillText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onClearOutgoing)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(AndropColors.AcceptPillBg)
                    .border(1.dp, AndropColors.AcceptPillBorder, CircleShape)
                    .clickable(onClick = onPickPhotos),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    tint = AndropColors.AcceptPillText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Photos",
                    color = AndropColors.AcceptPillText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(AndropColors.DeclinePillBg)
                    .clickable(onClick = onPickFiles),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = AndropColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Any Files",
                    color = AndropColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (outgoingFiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                outgoingFiles.forEach { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(AndropColors.SurfaceElevated)
                            .border(1.dp, AndropColors.Hairline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.name,
                                color = AndropColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = NetworkHelper.formatBytes(file.size),
                                color = AndropColors.TextSecondary,
                                fontSize = 12.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove",
                            tint = AndropColors.TextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onRemoveOutgoing(file.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionQrCard(
    mode: TransferMode,
    url: String?,
    qrBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    onRefreshNetwork: () -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenHotspotSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(AndropColors.SurfaceCard)
            .border(1.dp, AndropColors.Hairline, RoundedCornerShape(28.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (mode == TransferMode.RECEIVE) "Scan with iPhone Camera" else "Scan to Download on iPhone",
            color = AndropColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Both phones on same Wi-Fi or your Hotspot · No iPhone app needed",
            color = AndropColors.TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        if (qrBitmap != null && url != null) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = qrBitmap,
                    contentDescription = "Androp QR Code",
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AndropColors.SurfaceElevated)
                    .border(1.dp, AndropColors.Hairline, CircleShape)
                    .clickable { onCopyUrl(url) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = url,
                    color = AndropColors.AcceptPillText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy link",
                    tint = AndropColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(AndropColors.SurfaceElevated)
                    .border(1.dp, AndropColors.Hairline, RoundedCornerShape(20.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        tint = AndropColors.Warning,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Connect to Wi-Fi or turn on Mobile Hotspot",
                        color = AndropColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AndropColors.AcceptPillBg)
                                .border(1.dp, AndropColors.AcceptPillBorder, CircleShape)
                                .clickable(onClick = onOpenHotspotSettings)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Open Hotspot",
                                color = AndropColors.AcceptPillText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AndropColors.DeclinePillBg)
                                .clickable(onClick = onRefreshNetwork)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Retry",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(history: List<TransferRecord>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(AndropColors.SurfaceCard)
            .border(1.dp, AndropColors.Hairline, RoundedCornerShape(24.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Recent Transfers",
            color = AndropColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        history.take(8).forEach { rec ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AndropColors.SurfaceElevated)
                    .border(1.dp, AndropColors.Hairline, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AndropColors.AcceptPillBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (rec.direction == TransferMode.RECEIVE)
                            Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = AndropColors.AcceptPillText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rec.fileName,
                        color = AndropColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(NetworkHelper.formatBytes(rec.size))
                            if (rec.savedLocation.isNotBlank()) {
                                append(" · ")
                                append(rec.savedLocation)
                            }
                        },
                        color = AndropColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}
