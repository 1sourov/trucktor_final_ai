package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R

@Composable
fun SplashScreen() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFD50000),
                        Color(0xFFB30000),
                        Color(0xFF8B0000)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val screenAspectRatio = if (maxHeight.value > 0f) {
            maxWidth.value / maxHeight.value
        } else {
            0.45f
        }
        // Uploaded splash artwork is ~718x1599 (aspect ratio ~0.449).
        // Crop edge-to-edge on tall phones, and fit cleanly on wider screens/tablets so the bottom title is never clipped.
        val scaleMode = if (screenAspectRatio <= 0.50f) {
            ContentScale.Crop
        } else {
            ContentScale.Fit
        }

        Image(
            painter = painterResource(id = R.drawable.splash_screen_art),
            contentDescription = "ট্রাক্টর বন্ধু স্প্ল্যাশ",
            contentScale = scaleMode,
            alignment = Alignment.BottomCenter,
            modifier = Modifier.fillMaxSize()
        )
    }
}
