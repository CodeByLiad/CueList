package com.jinatra.cuelist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jinatra.cuelist.data.CueStore
import com.jinatra.cuelist.data.Reminders
import com.jinatra.cuelist.data.Settings
import com.jinatra.cuelist.ui.CueListRoot
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.theme.CueListTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Reminders.channel(this)
        setContent {
            val store = remember { CueStore(applicationContext) }
            val settings by store.settings.collectAsStateWithLifecycle(Settings())
            val library by store.library.collectAsStateWithLifecycle(initialValue = null)
            val systemDark = isSystemInDarkTheme()
            val dark = if (settings.followSystem) systemDark else settings.dark

            CueListTheme(accent = settings.accent, dark = dark) {
                val lib = library
                if (lib == null) {
                    // One frame, maybe two, while the library is read off disk. A spinner here
                    // would flash and be gone before anyone could see what it was for.
                    Box(Modifier.fillMaxSize().background(Cue.colors.bg1))
                } else {
                    CueListRoot(
                        store = store,
                        library = lib,
                        settings = settings,
                        scope = rememberCoroutineScope(),
                    )
                }
            }
        }
    }
}
