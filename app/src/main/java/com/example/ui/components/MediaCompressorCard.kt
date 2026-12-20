package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CompressedImageResult
import com.example.core.CompressionPreset
import com.example.core.MediaCompressor
import com.example.core.VideoInspectionResult
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch

/**
 * Zero-permission Android Photo Picker + Ultra-Compact WebP image compressor & video size inspector.
 * Keeps app 100% Google Play compliant (no READ_MEDIA_IMAGES / READ_MEDIA_VIDEO permissions).
 */
@Composable
fun MediaCompressorCard(
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var preset by remember { mutableStateOf(CompressionPreset.ULTRA) }
    var isWorking by remember { mutableStateOf(false) }
    var imageResult by remember { mutableStateOf<CompressedImageResult?>(null) }
    var videoResult by remember { mutableStateOf<VideoInspectionResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            videoResult = null
            errorMsg = null
            isWorking = true
            scope.launch {
                MediaCompressor.compressImage(context, uri, preset)
                    .onSuccess { res ->
                        imageResult = res
                        onToast("ছবি ${res.savingsPercent}% ছোট করা হয়েছে (${MediaCompressor.formatBytes(res.compressedBytes)})!")
                    }
                    .onFailure { err ->
                        errorMsg = err.localizedMessage ?: "ছবি কম্প্রেস করা যায়নি।"
                    }
                isWorking = false
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageResult = null
            errorMsg = null
            isWorking = true
            scope.launch {
                MediaCompressor.inspectVideo(context, uri)
                    .onSuccess { res ->
                        videoResult = res
                        onToast("ভিডিও সাইজ ও থাম্বনেইল বিশ্লেষণ সম্পন্ন!")
                    }
                    .onFailure { err ->
                        errorMsg = err.localizedMessage ?: "ভিডিও বিশ্লেষণ করা যায়নি।"
                    }
                isWorking = false
            }
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Compress, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("পিক ও ভিডিও সাইজ কমানো (Auto Compressor)", style = MaterialTheme.typography.titleMedium)
                    Text("সরাসরি আপলোডের আগে ছবি WebP-তে আল্ট্রা ছোট করে", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Compression Preset Chips
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompressionPreset.entries.forEach { p ->
                    FilterChip(
                        selected = preset == p,
                        onClick = { preset = p },
                        label = { Text(p.labelBn, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("compress_preset_${p.name.lowercase()}")
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !isWorking,
                    modifier = Modifier.weight(1f).testTag("pick_compress_image_btn")
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ছবি নির্বাচন")
                }
                OutlinedButton(
                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    enabled = !isWorking,
                    modifier = Modifier.weight(1f).testTag("pick_inspect_video_btn")
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ভিডিও চেক")
                }
            }

            if (isWorking) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("সাইজ কমানো হচ্ছে...", style = MaterialTheme.typography.bodySmall)
                }
            }

            errorMsg?.let { msg ->
                Text(msg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            imageResult?.let { res ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(
                                text = "${MediaCompressor.formatBytes(res.originalBytes)} → ${MediaCompressor.formatBytes(res.compressedBytes)}",
                                containerColor = SuccessGreen.copy(alpha = 0.14f),
                                contentColor = SuccessGreen
                            )
                            Text(
                                text = "${res.savingsPercent}% ছোট!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = SuccessGreen
                            )
                        }
                        Image(
                            bitmap = res.bitmap.asImageBitmap(),
                            contentDescription = "Compressed preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Text(
                            text = "${res.width}×${res.height} px • WebP Q${res.qualityUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    MediaCompressor.saveCompressedImageToGallery(context, res)
                                        .onSuccess { path -> onToast("গ্যালারিতে সেভ হয়েছে: $path") }
                                        .onFailure { onToast("সেভ ব্যর্থ: ${it.localizedMessage}") }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_compressed_image_btn")
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("কম্প্রেসড ছবি গ্যালারিতে সেভ করুন")
                        }
                    }
                }
            }

            videoResult?.let { v ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            text = "আসল: ${MediaCompressor.formatBytes(v.originalBytes)} • ${MediaCompressor.formatDuration(v.durationMs)}",
                            containerColor = WarningAmber.copy(alpha = 0.14f),
                            contentColor = WarningAmber
                        )
                        Text(
                            text = "রেজোলিউশন: ${v.width}×${v.height} | প্রস্তাবিত কমপ্যাক্ট টার্গেট:\n• 480p Web: ~${MediaCompressor.formatBytes(v.estimated480pBytes)}\n• 360p Ultra Small: ~${MediaCompressor.formatBytes(v.estimated360pBytes)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        v.compressedThumbnail?.let { thumb ->
                            Text("অটো-কম্প্রেসড থাম্বনেইল (${MediaCompressor.formatBytes(thumb.compressedBytes)} WebP):", style = MaterialTheme.typography.labelSmall)
                            Image(
                                bitmap = thumb.bitmap.asImageBitmap(),
                                contentDescription = "Video thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(10.dp))
                            )
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        MediaCompressor.saveCompressedImageToGallery(context, thumb, "hs_video_thumb")
                                            .onSuccess { onToast("থাম্বনেইল সেভ হয়েছে: $it") }
                                            .onFailure { onToast("থাম্বনেইল সেভ হয়নি।") }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("থাম্বনেইল সেভ করুন") }
                        }
                        Text(
                            text = "ফ্রি হোস্টিং নোট: ভারী ভিডিও Firebase/Cloudflare-এ সরাসরি না রেখে YouTube বা Google Drive-এ আপলোড করে লিংক যুক্ত করুন (০ টাকা খরচ)।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
