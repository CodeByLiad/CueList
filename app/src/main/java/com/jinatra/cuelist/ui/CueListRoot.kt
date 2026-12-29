package com.jinatra.cuelist.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.jinatra.cuelist.BuildConfig
import com.jinatra.cuelist.data.CueStore
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Reminders
import com.jinatra.cuelist.data.Settings
import com.jinatra.cuelist.ui.road.RoadScreen
import com.jinatra.cuelist.ui.screens.AboutScreen
import com.jinatra.cuelist.ui.screens.AddScreen
import com.jinatra.cuelist.ui.screens.AppearanceScreen
import com.jinatra.cuelist.ui.screens.ByHandScreen
import com.jinatra.cuelist.ui.screens.ImportScreen
import com.jinatra.cuelist.ui.screens.ListScreen
import com.jinatra.cuelist.ui.screens.SettingsScreen
import com.jinatra.cuelist.ui.screens.StatsScreen
import com.jinatra.cuelist.ui.screens.TitleScreen
import com.jinatra.cuelist.ui.theme.Cue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Where you can be. A list, not a graph: everything returns the way it came. */
sealed interface Dest {
    data object Road : Dest
    data class OneTitle(val id: String) : Dest
    data object MyList : Dest
    data object Add : Dest
    data object ByHand : Dest
    data object Import : Dest
    data object Stats : Dest
    data object Settings : Dest
    data object Appearance : Dest
    data object About : Dest
}

/**
 * The whole app.
 *
 * [CueStore] is the only source of truth: every change is written to it and read back, so a
 * rotation, a process death and a cold start all land on the same state without a second copy
 * of it living in the UI.
 */
@Composable
fun CueListRoot(
    store: CueStore,
    library: Library,
    settings: Settings,
    scope: CoroutineScope,
    today: LocalDate = LocalDate.now(),
) {
    val stack = remember { mutableStateListOf<Dest>(Dest.Road) }
    val here = stack.last()

    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { Reminders.reschedule(context, library, settings.reminders, today) }

    fun push(d: Dest) { stack.add(d) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun home() { stack.removeRange(1, stack.size) }

    /**
     * Every write reschedules the alarms. A date that moved, a title dropped or a reminder
     * switched off all have to reach the alarm manager, and doing it on every write is one
     * rule instead of a list of cases to keep in step.
     */
    fun edit(f: (Library) -> Library) {
        val next = f(library)
        scope.launch { store.save(next) }
        Reminders.reschedule(context, next, settings.reminders, today)
    }

    /** Android 13 and up will not post anything until the user says yes. */
    fun wantReminder() {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(context)) {
            askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    /*
     * The status bar draws over whatever is beneath it, so its icons have to be told which.
     *
     * The road and a title screen are always a dark flood - the title's own tint, or its
     * artwork - whichever mode the app is in, so they want light icons. Everywhere else the
     * page colour decides. Without this, light mode put white icons on a cream bar and the
     * clock simply vanished.
     */
    val view = LocalView.current
    val darkBehindBar = here is Dest.Road || here is Dest.OneTitle || settings.dark
    if (!view.isInEditMode) {
        LaunchedEffect(darkBehindBar) {
            val window = (view.context as? android.app.Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                !darkBehindBar
        }
    }

    // A title removed while you are looking at it would otherwise leave an empty screen.
    LaunchedEffect(library, here) {
        val d = here
        if (d is Dest.OneTitle && library.byId(d.id) == null) pop()
    }

    Box(Modifier.fillMaxSize().background(Cue.colors.bg1)) {
        AnimatedContent(
            targetState = here,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(160)) },
            label = "screen",
        ) { dest ->
            when (dest) {
                Dest.Road -> RoadScreen(
                    library = library,
                    today = today,
                    tintFromRoad = settings.tintFromRoad,
                    onOpenTitle = { push(Dest.OneTitle(it)) },
                    onSettings = { push(Dest.Settings) },
                    onList = { push(Dest.MyList) },
                    onStats = { push(Dest.Stats) },
                    onAdd = { push(Dest.Add) },
                    onImport = { push(Dest.Import) },
                )

                is Dest.OneTitle -> {
                    val title = library.byId(dest.id)
                    if (title != null) {
                        TitleScreen(
                            title = title,
                            library = library,
                            today = today,
                            onBack = { pop() },
                            onSeen = { n -> edit { it.setSeen(title.id, n, today) } },
                            onToggleFilm = { edit { it.toggleFilm(title.id, today) } },
                            onStatus = { s -> edit { it.setStatus(title.id, s) } },
                            onRate = { r -> edit { it.setRating(title.id, r) } },
                            onWhere = { w -> edit { it.setWhere(title.id, w) } },
                            onRemind = { on ->
                                if (on) wantReminder()
                                edit { it.setRemind(title.id, on) }
                            },
                            onRemove = { edit { it.remove(title.id) }; pop() },
                        )
                    }
                }

                Dest.MyList -> ListScreen(
                    library = library,
                    onBack = { pop() },
                    onOpen = { push(Dest.OneTitle(it)) },
                    onAdd = { push(Dest.Add) },
                )

                Dest.Add -> AddScreen(
                    library = library,
                    onBack = { pop() },
                    onOpen = { push(Dest.OneTitle(it)) },
                    onByHand = { push(Dest.ByHand) },
                    onImport = { push(Dest.Import) },
                )

                Dest.ByHand -> ByHandScreen(
                    library = library,
                    onBack = { pop() },
                ) { t ->
                    edit { it.add(t) }
                    home()
                    push(Dest.OneTitle(t.id))
                }

                Dest.Import -> ImportScreen(
                    library = library,
                    onBack = { pop() },
                ) { made ->
                    edit { lib -> made.fold(lib) { acc, t -> acc.add(t) } }
                    home()
                    push(Dest.MyList)
                }

                Dest.Stats -> StatsScreen(library, today) { pop() }

                Dest.Settings -> SettingsScreen(
                    library = library,
                    settings = settings,
                    version = BuildConfig.VERSION_NAME,
                    onBack = { pop() },
                    onAppearance = { push(Dest.Appearance) },
                    onImport = { push(Dest.Import) },
                    onAbout = { push(Dest.About) },
                    onTint = { on -> scope.launch { store.setTintFromRoad(on) } },
                    onReminders = { on ->
                        if (on) wantReminder()
                        scope.launch { store.setReminders(on) }
                        Reminders.reschedule(context, library, on, today)
                    },
                    onSpoilers = { on -> scope.launch { store.setHideSpoilers(on) } },
                    onErase = {
                        Reminders.reschedule(context, library, false, today)
                        scope.launch { store.eraseLibrary() }
                        home()
                    },
                    exportJson = { store.exportJson(library) },
                )

                Dest.Appearance -> AppearanceScreen(
                    settings = settings,
                    onBack = { pop() },
                    onAccent = { a -> scope.launch { store.setAccent(a) } },
                    onDark = { d -> scope.launch { store.setDark(d) } },
                    onFollowSystem = { f -> scope.launch { store.setFollowSystem(f) } },
                )

                Dest.About -> AboutScreen(BuildConfig.VERSION_NAME) { pop() }
            }
        }
    }
}
