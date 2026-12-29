package com.jinatra.cuelist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import com.jinatra.cuelist.ui.CueListRoot
import com.jinatra.cuelist.ui.theme.CueAccent
import com.jinatra.cuelist.ui.theme.CueListTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // TODO: persist both to DataStore once the settings screen exists.
            val systemDark = isSystemInDarkTheme()
            var accent by remember { mutableStateOf(CueAccent.Ember) }
            var dark by remember(systemDark) { mutableStateOf(systemDark) }
            CueListTheme(accent = accent, dark = dark) {
                CueListRoot(
                    accent = accent,
                    dark = dark,
                    onAccent = { accent = it },
                    onDark = { dark = it },
                )
            }
        }
    }
}
