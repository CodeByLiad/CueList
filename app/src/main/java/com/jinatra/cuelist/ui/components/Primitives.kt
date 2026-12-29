package com.jinatra.cuelist.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.Size

/** A one-pixel rule in the hairline colour. The only divider in the app. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(Size.hairline)
            .background(Cue.colors.hairline)
    )
}

/** Progress through a season. A filled track, never a percentage in words. */
@Composable
fun ProgressTrack(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(Size.progress)
            .clip(RoundedCornerShape(Size.progress / 2))
            .background(Cue.colors.hairline)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(Size.progress)
                .clip(RoundedCornerShape(Size.progress / 2))
                .background(Cue.colors.accent)
        )
    }
}

/** A status chip. 2:1 horizontal-to-vertical padding, as the standards require. */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(Size.hairline * 4))
            .background(Cue.colors.bg2)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        androidx.compose.material3.Text(
            text, style = Cue.type.micro, color = Cue.colors.dim,
        )
    }
}
