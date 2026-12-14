package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hardware.DeviceHardwareReport
import com.example.hardware.HardwareBenchmarkResult
import com.example.ui.components.TierBadgePill
import com.example.ui.i18n.SvideoStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HardwareLabScreen(
    strings: SvideoStrings,
    report: DeviceHardwareReport,
    benchmarkResult: HardwareBenchmarkResult?,
    isBenchmarking: Boolean,
    onRunBenchmark: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.hardwareLabTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = report.deviceName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${report.socOrHardware} • ${report.androidVersion}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            TierBadgePill(tier = report.tier)
                        }

                        Button(
                            onClick = onRunBenchmark,
                            enabled = !isBenchmarking,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("run_benchmark_button")
                        ) {
                            if (isBenchmarking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(strings.benchmarking)
                            } else {
                                Icon(Icons.Filled.Speed, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.runBenchmark)
                            }
                        }
                    }
                }
            }

            if (benchmarkResult != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                                Text(
                                    text = "Live Benchmark Score: ${benchmarkResult.multiCoreScore}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "Multi-core SHA-256 Compute: ${benchmarkResult.computeOpsDurationMs} ms • Codec Probe: ${benchmarkResult.codecProbeDurationMs} ms",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Verified Max Decode: ${benchmarkResult.maxVerifiedDecodeResolution} (${benchmarkResult.hardwareDecodersActive} HW codecs)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // CPU, RAM & Display Telemetry
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Real System & Display Telemetry",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        SpecRow("CPU Cores & ABI", "${report.cpuCores} Cores • ${report.abiList.joinToString(", ")}")
                        report.maxCpuClockMhz?.let { mhz ->
                            SpecRow("Max CPU Clock", "$mhz MHz")
                        }
                        SpecRow(
                            "RAM (Available / Total)",
                            "${report.availableRamMb} MB / ${report.totalRamMb} MB"
                        )
                        val usedFrac = (1f - (report.availableRamMb.toFloat() / report.totalRamMb.coerceAtLeast(1L).toFloat())).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { usedFrac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                        )
                        SpecRow(
                            "Screen & Refresh",
                            "${report.screenWidthPx}x${report.screenHeightPx} • ${report.refreshRateHz.roundToInt()}Hz (Max ${report.maxRefreshRateHz.roundToInt()}Hz)"
                        )
                        SpecRow(
                            "HDR & Wide Color",
                            if (report.hdrSupported) report.hdrTypes.joinToString(", ") else "SDR (${if (report.wideColorGamut) "Wide Gamut" else "Standard"})"
                        )
                        SpecRow("Graphics API", "OpenGL ES ${report.glEsVersion} • Vulkan: ${if (report.vulkanSupported) "Yes" else "No"}")
                        SpecRow("Power & Thermal", "Battery ${report.batteryLevelPercent}% • ${report.thermalStatusLabel}")
                    }
                }
            }

            // Adaptive Playback Profile Applied
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Adaptive SVIDEO Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        SpecRow("Decoder Mode", report.adaptiveProfile.recommendedDecoderMode)
                        SpecRow("Target Max Resolution", report.adaptiveProfile.maxRecommendedResolution)
                        SpecRow("ExoPlayer Buffer", "${report.adaptiveProfile.minBufferMs / 1000}s – ${report.adaptiveProfile.maxBufferMs / 1000}s")
                        SpecRow("Thumbnail Workers", "${report.adaptiveProfile.thumbnailConcurrency} threads")
                    }
                }
            }

            // Real MediaCodecList Hardware Decoders
            item {
                Text(
                    text = "MediaCodecList Video Decoders",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(report.codecs) { codec ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(codec.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = codec.decoderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Max ${codec.maxWidth}x${codec.maxHeight} @ ${codec.maxFps}fps",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (codec.isHardwareAccelerated) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = if (codec.isHardwareAccelerated) "HW ACCEL" else "SW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
