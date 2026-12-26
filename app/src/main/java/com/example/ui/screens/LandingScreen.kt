package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.NeonStatusPill
import com.example.ui.components.XrnGlassCard
import com.example.ui.components.XrnGradientButton
import com.example.ui.components.XrnOrbBadge
import com.example.ui.components.isXrnDark
import com.example.ui.theme.XrnNeonGreen
import com.example.ui.theme.XrnPurpleGlow
import com.example.ui.theme.XrnPurplePrimary
import kotlinx.coroutines.delay

@Composable
fun LandingScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onGetStarted: () -> Unit,
    onOpenLegal: () -> Unit
) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(80)
        revealed = true
    }

    val heroPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_xrn_hero_1798134554751)
    } else null

    val dark = isXrnDark()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Subtle ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            XrnPurplePrimary.copy(alpha = if (dark) 0.24f else 0.12f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                // Top Brand Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        XrnOrbBadge(size = 36.dp)
                        Text(
                            text = "XRN AI",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.testTag("landing_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Hero Visual Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(24.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    AsyncImage(
                        model = R.drawable.img_xrn_hero_1798134554751,
                        contentDescription = "XRN AI neural energy visualization",
                        placeholder = heroPreview,
                        error = heroPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x22060A13),
                                        Color(0xCC060A13)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NeonStatusPill(label = "STREAMING • GEMINI 4 HYDROGEN")
                        Text(
                            text = "Your Intelligent AI Companion",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + slideInVertically { it / 5 }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = buildAnnotatedString {
                                append("Think faster.\nBuild ")
                                withStyle(
                                    SpanStyle(
                                        brush = Brush.linearGradient(
                                            listOf(XrnPurplePrimary, XrnPurpleGlow, XrnNeonGreen)
                                        )
                                    )
                                ) {
                                    append("beyond limits.")
                                }
                            },
                            style = MaterialTheme.typography.displayLarge
                        )
                        Text(
                            text = "Private, real-time Gemini streaming conversations with code highlighting, multimodal vision, and cloud-synced history in one native workspace.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Capability Highlights
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LandingFeatureRow(
                        icon = Icons.Rounded.Bolt,
                        tint = XrnNeonGreen,
                        title = "Real-Time Streaming & Failover",
                        description = "Token-by-token Gemini responses with automatic fallback for uninterrupted flow."
                    )
                    LandingFeatureRow(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = XrnPurpleGlow,
                        title = "Rich Markdown, Code & Vision",
                        description = "Syntax-tinted copyable code blocks, tables, and Photo Picker image analysis."
                    )
                    LandingFeatureRow(
                        icon = Icons.Rounded.Shield,
                        tint = XrnPurplePrimary,
                        title = "Zero-Trust Private Workspace",
                        description = "Google Sign-In with App Check attestation and per-user Firestore isolation."
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                XrnGradientButton(
                    text = "Launch XRN AI",
                    onClick = onGetStarted,
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    testTag = "landing_get_started_button"
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onOpenLegal,
                        modifier = Modifier.testTag("landing_legal_button")
                    ) {
                        Text(
                            text = "Privacy & Terms • Free-Tier Transparent",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandingFeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String
) {
    XrnGlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}
