package com.pedrogm.tdtflow.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pedrogm.tdtflow.R
import kotlinx.coroutines.delay

private val BrandInk = Color(0xFF1F2430)
private val BrandAmber = Color(0xFFE8A33D)
private val BrandCream = Color(0xFFFFF6E9)

private const val SPLASH_VISIBLE_MS = 1_200L
private const val SPLASH_FADE_MS = 350

/**
 * Muestra el splash de la marca TeckelSoft al arrancar la app y después el
 * contenido. Solo aparece una vez por arranque (sobrevive a giros de pantalla).
 * El contenido se compone desde el principio, así los canales ya cargan detrás.
 */
@Composable
fun TeckelSoftSplashHost(content: @Composable () -> Unit) {
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(SPLASH_VISIBLE_MS)
            showSplash = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        content()
        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(tween(0)),
            exit = fadeOut(tween(SPLASH_FADE_MS)),
        ) {
            TeckelSoftSplash()
        }
    }
}

@Composable
private fun TeckelSoftSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandInk),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.ic_teckelsoft),
                contentDescription = null,
                colorFilter = ColorFilter.tint(BrandAmber),
                modifier = Modifier.width(160.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Teckel") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Light)) { append("Soft") }
                },
                color = BrandCream,
                fontSize = 32.sp,
            )
        }
    }
}
