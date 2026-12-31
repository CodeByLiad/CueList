package com.jinatra.cuelist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jinatra.cuelist.data.CueStore
import com.jinatra.cuelist.data.Opening
import com.jinatra.cuelist.data.Reminders
import com.jinatra.cuelist.data.RoadWidget
import com.jinatra.cuelist.data.Settings
import androidx.compose.runtime.CompositionLocalProvider
import com.jinatra.cuelist.ui.CueListRoot
import com.jinatra.cuelist.ui.components.LocalShowPosters
import com.jinatra.cuelist.ui.theme.Cue
import com.jinatra.cuelist.ui.screens.SplashScreen
import com.jinatra.cuelist.ui.screens.splashPlayed
import com.jinatra.cuelist.ui.theme.CueListTheme

class MainActivity : ComponentActivity() {

    /**
     * Which title a widget tap asked for, if any.
     *
     * Compose state rather than a value read once, because the activity is single-top from a
     * widget's point of view: a second tap arrives at [onNewIntent] with the activity already
     * running, and a plain field read in onCreate would never see it.
     */
    private var openTitle by mutableStateOf<String?>(null)

    /**
     * A `cuelist://auth` address the sign-in email sent us back to, if that is how we got here.
     *
     * Same reason as [openTitle]: the common case is the app already running behind the
     * browser, so this arrives at [onNewIntent] rather than at onCreate.
     */
    private var signInLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Reminders.channel(this)
        openTitle = intent?.getStringExtra(RoadWidget.EXTRA_TITLE)
        signInLink = signInLinkIn(intent)

        // Before a single frame is drawn. What the opening screens show takes two round trips
        // to work out -- the titles, then their pictures -- and the animation is long enough
        // to cover both only if the asking starts now rather than when those screens compose.
        val store = CueStore(applicationContext)
        Opening.begin(this, store)

        setContent {
            val settings by store.settings.collectAsStateWithLifecycle(Settings())
            val library by store.library.collectAsStateWithLifecycle(initialValue = null)
            // null until read, like the library: showing the road for one frame and then
            // replacing it with the intro would be worse than one more blank frame.
            val onboarded by store.onboarded.collectAsStateWithLifecycle(initialValue = null)
            val systemDark = isSystemInDarkTheme()
            val dark = if (settings.followSystem) systemDark else settings.dark

            CueListTheme(accent = settings.accent, dark = dark) {
                // Whether covers may fetch a poster travels with the theme, because every
                // list row and road tile needs it and none of them should have to be told.
                CompositionLocalProvider(LocalShowPosters provides settings.showPosters) {
                    val lib = library
                    val seen = onboarded

                    // The opening plays over the top while the library is read off disk, so the
                    // two and a half seconds buy something rather than only costing it.
                    var splashDone by rememberSaveable { mutableStateOf(splashPlayed) }

                    if (!splashDone) {
                        SplashScreen(
                            accent = Cue.colors.accent,
                            ready = { Opening.ready() },
                            onDone = { splashPlayed = true; splashDone = true },
                        )
                    } else if (lib == null || seen == null) {
                        // One frame, maybe two, while the library is read off disk. A spinner
                        // here would flash and be gone before anyone could see what it was for.
                        Box(Modifier.fillMaxSize().background(Cue.colors.bg1))
                    } else {
                        CueListRoot(
                            store = store,
                            library = lib,
                            settings = settings,
                            onboarded = seen,
                            scope = rememberCoroutineScope(),
                            openTitle = openTitle,
                            onOpened = { openTitle = null },
                            signInLink = signInLink,
                            onLinkUsed = { signInLink = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openTitle = intent.getStringExtra(RoadWidget.EXTRA_TITLE)
        signInLinkIn(intent)?.let { signInLink = it }
    }

    /**
     * Only a VIEW of our own scheme counts. A launcher tap and a widget tap both arrive here
     * too, and neither should be mistaken for somebody coming back from their email.
     */
    private fun signInLinkIn(intent: Intent?): String? = intent
        ?.takeIf { it.action == Intent.ACTION_VIEW }
        ?.data
        ?.takeIf { it.scheme == "cuelist" }
        ?.toString()
}
