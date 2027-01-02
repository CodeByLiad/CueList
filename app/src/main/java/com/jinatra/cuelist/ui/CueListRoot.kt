package com.jinatra.cuelist.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ScrollState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jinatra.cuelist.BuildConfig
import com.jinatra.cuelist.data.Cloud
import com.jinatra.cuelist.data.CueStore
import com.jinatra.cuelist.data.LauncherIcon
import com.jinatra.cuelist.data.Library
import com.jinatra.cuelist.data.Lookup
import com.jinatra.cuelist.data.Reminders
import com.jinatra.cuelist.data.RoadWidget
import com.jinatra.cuelist.data.Settings
import com.jinatra.cuelist.data.Sync
import com.jinatra.cuelist.data.SyncMarks
import com.jinatra.cuelist.data.SyncRunner
import com.jinatra.cuelist.data.Title
import com.jinatra.cuelist.ui.road.RoadScreen
import com.jinatra.cuelist.ui.screens.AboutScreen
import com.jinatra.cuelist.ui.screens.AddScreen
import com.jinatra.cuelist.ui.screens.AppearanceScreen
import com.jinatra.cuelist.ui.screens.ByHandScreen
import com.jinatra.cuelist.ui.screens.ImportScreen
import com.jinatra.cuelist.ui.screens.ListScreen
import com.jinatra.cuelist.ui.screens.OnboardingScreen
import com.jinatra.cuelist.ui.screens.SettingsScreen
import com.jinatra.cuelist.ui.screens.SignInSheet
import com.jinatra.cuelist.ui.screens.SignInUi
import com.jinatra.cuelist.ui.screens.DiaryScreen
import com.jinatra.cuelist.ui.screens.StatsScreen
import com.jinatra.cuelist.ui.screens.SyncScreen
import com.jinatra.cuelist.ui.screens.SyncUi
import com.jinatra.cuelist.ui.screens.TitleScreen
import com.jinatra.cuelist.ui.screens.WeekScreen
import com.jinatra.cuelist.ui.theme.Cue
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Where you can be. A list, not a graph: everything returns the way it came. */
sealed interface Dest {
    data object Road : Dest
    data class OneTitle(val id: String) : Dest
    data object MyList : Dest
    /**
     * The search, and what it is looking for.
     *
     * The text rides on the destination rather than living in the screen, so each visit to
     * the search is its own: open Dunkirk from a search for "Dunkirk", tap Tom Hardy in the
     * cast, and backing out returns through his films to "Dunkirk", still there. A single
     * shared box could only ever remember the last thing typed into it.
     */
    data class Add(val query: String = "") : Dest

    /**
     * A title from a search, read before it is anything of yours.
     *
     * Tapping a result used to add it on the spot, so the only way to find out what something
     * was, who was in it and whether it was any good was to put it on your list and take it
     * off again. This is that page without the commitment: the same artwork, score, director,
     * synopsis and cast, and one button to keep it.
     */
    data class Peek(val found: Lookup.Found) : Dest
    data object ByHand : Dest
    data object Import : Dest
    data object Week : Dest
    data object Stats : Dest
    data object Diary : Dest
    data object Settings : Dest
    data object Appearance : Dest
    data object About : Dest
    data object Sync : Dest
}

/**
 * The whole app.
 *
 * [CueStore] is the only source of truth: every change is written to it and read back, so a
 * rotation, a process death and a cold start all land on the same state without a second copy
 * of it living in the UI.
 */
/**
 * What one sweep of the catalogues came back with.
 *
 * [named] counts only the titles a catalogue actually claimed, not the ones merely asked
 * about. [stopped] means nobody answered and the sweep gave up early, and [busy] says whether
 * that silence was a rate limit or an unreachable service.
 */
data class Swept(val named: Int, val stopped: Boolean, val busy: Boolean)

/** How long to sit out a ceiling, and how many times, before calling a sweep done for now. */
private const val WAIT_MS = 21_000L
private const val MAX_WAITS = 8

@Composable
fun CueListRoot(
    store: CueStore,
    library: Library,
    settings: Settings,
    /** False on a fresh install, until the intro has been seen or skipped. */
    onboarded: Boolean = true,
    scope: CoroutineScope,
    today: LocalDate = LocalDate.now(),
    /** A title a widget tap asked for, or null. Cleared through [onOpened] once honoured. */
    openTitle: String? = null,
    onOpened: () -> Unit = {},
    /** A `cuelist://auth` link the sign-in email sent back, or null. Cleared through [onLinkUsed]. */
    signInLink: String? = null,
    onLinkUsed: () -> Unit = {},
) {
    val stack = remember { mutableStateListOf<Dest>(Dest.Road) }
    val here = stack.last()

    /**
     * How far each screen worth coming back to was scrolled.
     *
     * This composition outlives every destination under it, and they do not outlive each
     * other: pushing a title takes My list out of the tree entirely and everything it
     * remembered goes with it. That is why opening the fortieth poster on a long list and
     * pressing back landed you at the first one again, hunting for where you had been.
     * Held up here the offset survives the trip, for the same reason and in the same place
     * as the search [Dest.Add] carries.
     *
     * Keyed by screen rather than by stack entry, because there is only ever one My list and
     * one Add, and a map that grew an entry per visit would be a leak.
     */
    val scrolls = remember { mutableMapOf<String, ScrollState>() }
    fun scrollFor(screen: String): ScrollState = scrolls.getOrPut(screen) { ScrollState(0) }

    /** The last search the Add screen ran, and what came back. Held for the same reason. */
    var lastSearch by remember { mutableStateOf<Pair<String, Lookup.Results>?>(null) }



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
        // The widget is redrawn after the write lands, not beside it. Asking for a redraw
        // while the save was still in flight meant the widget read the library as it was a
        // moment ago and drew yesterday's count — which it did, on a real home screen, until
        // this line moved inside the coroutine.
        scope.launch {
            store.save(next)
            RoadWidget.refresh(context)
        }
        Reminders.reschedule(context, next, settings.reminders, today)
    }

    val marks by store.sync.collectAsState(initial = SyncMarks())
    val runner = remember(store) { SyncRunner(store) }
    var syncBusy by remember { mutableStateOf(false) }
    var syncNote by remember { mutableStateOf<String?>(null) }
    var syncFailed by remember { mutableStateOf(false) }
    var codeSentTo by remember { mutableStateOf<String?>(null) }

    fun say(text: String?, failed: Boolean = false) {
        syncNote = text; syncFailed = failed
    }

    fun applyOutcome(outcome: SyncRunner.Outcome) {
        when (outcome) {
            is SyncRunner.Outcome.Already -> {
                scope.launch {
                    store.setSession(outcome.session)
                    store.setMarks(Sync.fingerprint(library), outcome.stamp, System.currentTimeMillis())
                }
                say("Already up to date")
            }
            is SyncRunner.Outcome.Pushed -> {
                scope.launch {
                    store.setSession(outcome.session)
                    store.setMarks(Sync.fingerprint(library), outcome.stamp, System.currentTimeMillis())
                }
                say("Backed up")
            }
            is SyncRunner.Outcome.Replaced -> {
                scope.launch {
                    store.save(outcome.library)
                    store.setSession(outcome.session)
                    store.setMarks(
                        Sync.fingerprint(outcome.library),
                        outcome.stamp,
                        System.currentTimeMillis(),
                    )
                    RoadWidget.refresh(context)
                }
                Reminders.reschedule(context, outcome.library, settings.reminders, today)
                say(
                    if (outcome.lostLocalEdits) {
                        // Shortened, not dropped: this is the one note that says something
                        // was lost, and it has to keep saying it.
                        "Took the server's copy. Local changes were replaced."
                    } else {
                        "Brought the list down from the server"
                    },
                )
            }
            is SyncRunner.Outcome.Failed -> {
                if (outcome.signedOut) scope.launch { store.setSession(null) }
                say(outcome.reason, failed = true)
            }
        }
    }

    fun syncNow() {
        if (syncBusy) return
        syncBusy = true; say(null)
        scope.launch {
            applyOutcome(runner.run(library, marks))
            syncBusy = false
        }
    }

    /*
     * Signing in, which is a sheet and not a screen.
     *
     * The state lives up here rather than in the sheet because two different buttons open it
     * -- the welcome screen's and Settings' Backup row -- and because a code that has been
     * sent has to survive the sheet being swiped away and opened again.
     */
    var codeSentAt by remember { mutableLongStateOf(0L) }
    var signInOpen by remember { mutableStateOf(false) }

    fun sendCode(address: String) {
        if (syncBusy) return
        syncBusy = true; say(null)
        scope.launch {
            Cloud.requestCode(address)
                .onSuccess {
                    codeSentTo = address
                    codeSentAt = System.currentTimeMillis()
                    say("Code sent to $address")
                }
                .onFailure { say(it.message ?: "Could not send the code", true) }
            syncBusy = false
        }
    }

    fun verifyCode(entered: String) {
        val address = codeSentTo ?: return
        if (syncBusy) return
        syncBusy = true; say(null)
        scope.launch {
            Cloud.verifyCode(address, entered)
                .onSuccess { session ->
                    store.setSession(session)
                    codeSentTo = null
                    signInOpen = false
                    // Sign-in is the one moment a pull is expected: the point of signing in
                    // is to get the list that is up there.
                    applyOutcome(runner.run(library, SyncMarks(session = session)))
                }
                .onFailure { say(it.message ?: "That code was not accepted", true) }
            syncBusy = false
        }
    }

    /*
     * Coming back from the email.
     *
     * Supabase has already done the signing in by this point -- it checked the token on its
     * own server and sent the browser here with the session on the fragment -- so there is
     * nothing to ask it. Read the session out, keep it, and pull the list down, which is the
     * same ending the typed code has.
     */
    LaunchedEffect(signInLink) {
        val link = signInLink ?: return@LaunchedEffect
        onLinkUsed()
        // Already signed in, probably because the link was tapped twice. Saying nothing is
        // right: the second tap would only be refused, and nothing is wrong.
        if (marks.session != null) return@LaunchedEffect

        syncBusy = true; say(null)
        Cloud.sessionFromLink(link)
            .onSuccess { session ->
                store.setSession(session)
                codeSentTo = null
                signInOpen = false
                applyOutcome(runner.run(library, SyncMarks(session = session)))
            }
            .onFailure {
                // The sheet is the only place a note like this is drawn, and a link tapped
                // from an email usually arrives at a cold start with the welcome on screen.
                // Without this the app would open, say nothing, and look broken.
                signInOpen = true
                say(it.message ?: "That link was not accepted", true)
            }
        syncBusy = false
    }

    fun openSignIn() {
        say(null)
        signInOpen = true
    }

    /*
     * Handing the Google sign-in to the real browser.
     *
     * Not a web view inside the app: Google refuses to sign anyone in from one, and rightly,
     * since a password typed into a screen the app controls is a password the app could have
     * read. The browser already knows who is signed in on this phone, so in the usual case
     * this is one tap and a return trip, and what comes back arrives at the same door as the
     * email link.
     */
    fun openGoogle() {
        say(null)
        val opened = runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(Cloud.googleUrl()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
        // A phone with no browser at all. Rare, but the sheet would otherwise just sit there
        // looking as though the button were broken.
        if (!opened) say("No browser to open. Use the email instead.", true)
    }

    /** Drawn by whichever branch is on screen, so the sheet can rise over the welcome too. */
    val signInSheet: @Composable () -> Unit = {
        if (signInOpen) {
            SignInSheet(
                ui = SignInUi(
                    configured = Cloud.configured,
                    busy = syncBusy,
                    sentTo = codeSentTo,
                    sentAt = codeSentAt,
                    message = syncNote,
                    failed = syncFailed,
                ),
                onDismiss = { signInOpen = false },
                onSendCode = { sendCode(it) },
                onVerify = { verifyCode(it) },
                onStartOver = { codeSentTo = null; say(null) },
                onGoogle = { openGoogle() },
            )
        }
    }

    /*
     * The opening, before anything else, and only once.
     *
     * Only over the road: it can send somebody to the Backup screen to sign in, and that
     * screen has to be allowed to draw. When they come back the stack is at Road again and
     * the opening resumes at the step it had reached.
     */
    if (!onboarded && here == Dest.Road) {
        OnboardingScreen(
            onSignIn = { openSignIn() },
            signedIn = marks.session != null,
            onAdd = { founds ->
                edit { lib ->
                    var next = lib
                    founds.forEach { f ->
                        next = next.add(f.toTitle(next.titles.map { t -> t.id }.toSet()))
                    }
                    next
                }
            },
            onDone = { scope.launch { store.setOnboarded() } },
        )
        signInSheet()
        return
    }

    /** Android 13 and up will not post anything until the user says yes. */
    fun wantReminder() {
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(context)) {
            askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /*
     * Sync.
     *
     * The marks live in the store so they survive a restart; everything else here is screen
     * state and is meant to be forgotten. Nothing syncs on its own yet: a push that fires on
     * every tick of a checkbox would be a lot of round trips for a list somebody edits a few
     * times a week, and an automatic pull that replaces the list without being asked is the
     * one behaviour this app must not have. The button is honest about when it happens.
     */
    /*
     * Checking for new episodes.
     *
     * Asked for rather than automatic. A tracker that goes out to two services every time it
     * is opened spends somebody's battery and data on a question whose answer changes once a
     * week, and it would do it over a cellular connection on a train. One tap, and it says
     * what moved.
     */
    var checkBusy by remember { mutableStateOf(false) }
    var checkNote by remember { mutableStateOf<String?>(null) }

    /**
     * Fills in every title that is only a name, pacing itself and saving as it goes.
     *
     * Saved in batches rather than at the end, because the thing being fixed is a list of
     * sixty-odd titles: a sweep that keeps everything in hand until the last one loses the
     * lot if a service starts refusing halfway, or if the phone is put down. Returns how many
     * were found and whether it stopped early because a service asked us to wait.
     */
    suspend fun fillIn(plain: List<Title>, say: ((String) -> Unit)? = null): Swept {
        var named = 0
        var stopped = false
        var wasBusy = false
        var asked = 0
        val batch = mutableMapOf<String, Title>()
        // Through the store, not through edit. edit starts from the library Compose last
        // handed this screen, and a sweep writing every eight titles gets ahead of that: the
        // second batch would start from a snapshot taken before the first one landed and
        // write it away again. [CueStore.change] reads inside its own transaction.
        suspend fun save() {
            if (batch.isNotEmpty()) {
                val done = batch.toMap()
                batch.clear()
                store.change { it.merge(done) }
            }
        }
        for (t in plain) {
            // Sixty-six titles take over a minute at a pace the catalogues will tolerate, and
            // a minute of nothing reads as a button that does not work. It counts out loud.
            asked++
            if (plain.size > 4) say?.invoke("Looking up $asked of ${plain.size}\u2026")
            var got = Lookup.identify(t)
            // Being told to wait is not the end of the sweep. A first run over a long list
            // will always outrun somebody's ceiling -- the proxy's, AniList's -- and giving
            // up there is what leaves two thirds of a list painted with no way back but
            // another launch. It waits out the window and picks up the same title again.
            var waits = 0
            while (got.stop && got.busy && waits < MAX_WAITS) {
                waits++
                say?.invoke("Asked to wait\u2026 ${asked} of ${plain.size}")
                save()          // whatever is in hand is banked before a long sleep
                delay(WAIT_MS)
                got = Lookup.identify(t)
            }
            if (got.stop) { stopped = true; wasBusy = got.busy; break }
            // A miss still changes the title -- it is marked as looked at -- and still has to
            // be saved, or the same name is asked about again on every launch forever. Only a
            // title a catalogue actually claimed counts towards what the sweep says it found.
            if (got.title != t) batch[t.id] = got.title
            if (got.title.sourceId.isNotBlank()) named++
            if (batch.size >= 8) save()
            delay(Lookup.PACE_MS)
        }
        save()
        if (named > 0) {
            RoadWidget.refresh(context)
            Reminders.reschedule(context, store.library.first(), settings.reminders, today)
        }
        return Swept(named, stopped, wasBusy)
    }

    /**
     * Fill in what a pasted list could not say, without being asked.
     *
     * An import fills itself in as it lands, but that only ever helped lists pasted after the
     * version that does it. A list already sitting on somebody's phone stayed a column of
     * names until they found a button in Settings, which is not a fix, it is homework. This
     * runs once a launch, quietly, over whatever is still only a name and has not already
     * been asked about. It reads the library from the store rather than the parameter so it
     * cannot start from an empty snapshot taken before the load finished.
     */
    LaunchedEffect(Unit) {
        val saved = withTimeoutOrNull(10_000) { store.library.first { it.titles.isNotEmpty() } }
            ?: return@LaunchedEffect
        val plain = saved.titles.filter { it.sourceId.isBlank() && !it.looked }
        if (plain.isEmpty()) return@LaunchedEffect
        fillIn(plain)
    }

    fun checkEpisodes() {
        if (checkBusy) return
        val tracked = library.titles.filter { it.sourceId.isNotBlank() }
        // A pasted list arrives as names and nothing else, and used to be skipped here
        // forever: no id meant nothing to ask about, so sixty imported titles kept their
        // painted covers and their invented "1 episode, none out" for good. They are looked
        // up by name first, and from then on they are checked like everything else.
        val plain = library.titles.filter { it.sourceId.isBlank() }   // `looked` ignored: asked for
        if (tracked.isEmpty() && plain.isEmpty()) {
            checkNote = "Nothing on your list came from AniList or TMDB"
            return
        }
        checkBusy = true
        scope.launch {
            val sweep = fillIn(plain) { checkNote = it }
            val named = sweep.named
            val slow = sweep.stopped
            var moved = 0
            if (!slow) {
                var asked = 0
                val fresh = tracked.associate { t ->
                    asked++
                    if (tracked.size > 4) checkNote = "Checking $asked of ${tracked.size}\u2026"
                    val next = Lookup.refresh(t)
                    if (next != t) moved++
                    t.id to next
                }
                if (moved > 0) edit { it.merge(fresh) }
            }
            checkNote = when {
                // Said plainly, because the honest answer to a half-done sweep is that it is
                // half done. Silence here reads as "the fix does not work".
                slow && named > 0 && sweep.busy ->
                    "$named found, then asked to wait. Tap again for the rest"
                slow && named > 0 -> "$named found, then lost the connection. Tap again for the rest"
                slow && sweep.busy -> "A catalogue asked us to wait. Try again in a minute"
                slow -> "Could not reach a catalogue. Check the connection"
                named > 0 && moved > 0 -> "$named found, $moved with something new"
                named == 1 -> "1 found on a catalogue"
                named > 1 -> "$named found on a catalogue"
                moved == 0 -> "Nothing new since you last looked"
                moved == 1 -> "1 title brought something back"
                else -> "$moved titles brought something back"
            }
            checkBusy = false
        }
    }


    // A tap on a widget row names a title. It is honoured once and then forgotten, or coming
    // back to the app later would jump you to the same title again.
    LaunchedEffect(openTitle, library) {
        val wanted = openTitle ?: return@LaunchedEffect
        if (library.byId(wanted) != null) {
            home()
            push(Dest.OneTitle(wanted))
        }
        onOpened()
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

    /**
     * The launcher icon follows the accent, but not while you are watching.
     *
     * Switching which alias is enabled turns off the one the running task was launched from,
     * and Android ends a task whose root component has just been disabled. DONT_KILL_APP
     * spares the process, not the task, so doing this the moment a colour is tapped threw the
     * user out of Appearance and back to their home screen -- which is exactly what it looked
     * like: the app closing itself for choosing a colour.
     *
     * So it waits for the app to leave the screen. By the time anyone looks at the launcher
     * the icon is the new one, and nobody is thrown out of anything. [rememberUpdatedState]
     * keeps the last colour picked rather than the one in force when the watcher was made.
     */
    val owner = LocalLifecycleOwner.current
    val wantedIcon by rememberUpdatedState(settings.accent)
    DisposableEffect(owner) {
        val watcher = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) LauncherIcon.apply(context, wantedIcon)
        }
        owner.lifecycle.addObserver(watcher)
        onDispose { owner.lifecycle.removeObserver(watcher) }
    }

    // A title removed while you are looking at it would otherwise leave an empty screen. A title
    // that has not arrived yet is a different thing: adding one by hand opens its screen before
    // the write has been read back, and popping on that would bounce you to the road instead.
    // So only leave a title that was really there and has since gone.
    val arrived = remember { mutableSetOf<String>() }
    LaunchedEffect(library, here) {
        val d = here
        if (d is Dest.OneTitle) {
            if (library.byId(d.id) != null) arrived += d.id else if (d.id in arrived) pop()
        }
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
                    onWeek = { push(Dest.Week) },
                    onList = { push(Dest.MyList) },
                    onStats = { push(Dest.Stats) },
                    onAdd = { push(Dest.Add()) },
                    onImport = { push(Dest.Import) },
                )

                is Dest.OneTitle -> {
                    val title = library.byId(dest.id)
                    if (title != null) {
                        // What the critics said, asked once in the life of a title and then
                        // kept. The budget behind it is a thousand a day for everyone on this
                        // build, and a tomato moves by a point a year, so asking again every
                        // time somebody opens a page would spend the allowance on nothing.
                        // The mark is set whether or not anybody had scored it, so an obscure
                        // film is asked about once rather than on every visit.
                        LaunchedEffect(title.id, title.sourceId) {
                            if (!title.scored && title.sourceId.isNotBlank()) {
                                val got = Lookup.critics(title.sourceId)
                                if (got != null) {
                                    store.change { lib ->
                                        lib.replace(title.id) {
                                            it.copy(
                                                tomato = got.tomato,
                                                metacritic = got.metacritic,
                                                scored = true,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // The rest of what the catalogue knows, once in the life of a title.
                        //
                        // A library built before a field existed is full of titles with good
                        // ids and nothing in that field -- every one of them had a trailer on
                        // TMDB the whole time and no way to show it. Settings has a button
                        // that sweeps the lot, but a button somebody has to find is homework,
                        // not a fix. Opening the page is when the answer is actually wanted,
                        // so that is when it is fetched, and [Title.detailed] means it is
                        // fetched exactly once even where the answer turns out to be nothing.
                        LaunchedEffect(title.id, title.sourceId) {
                            if (!title.detailed && title.sourceId.isNotBlank()) {
                                val next = runCatching { Lookup.refresh(title) }.getOrNull()
                                if (next != null && next != title) {
                                    store.change { lib -> lib.replace(title.id) { next } }
                                }
                            }
                        }
                        TitleScreen(
                            title = title,
                            library = library,
                            today = today,
                            onBack = { pop() },
                            onSeen = { n -> edit { it.setSeen(title.id, n, today) } },
                            onSeenTo = { n -> edit { it.setSeenTo(title.id, n, today) } },
                            onToggleFilm = { edit { it.toggleFilm(title.id, today) } },
                            onStatus = { s -> edit { it.setStatus(title.id, s) } },
                            onRate = { r -> edit { it.setRating(title.id, r) } },
                            onWhere = { w -> edit { it.setWhere(title.id, w) } },
                            onAddToList = { n -> edit { it.addToList(title.id, n) } },
                            onRemoveFromList = { n -> edit { it.removeFromList(title.id, n) } },
                            onRemind = { on ->
                                if (on) wantReminder()
                                edit { it.setRemind(title.id, on) }
                            },
                            onPerson = { who -> push(Dest.Add(who)) },
                            onRemove = { edit { it.remove(title.id) }; pop() },
                        )
                    }
                }

                is Dest.Peek -> {
                    // Already yours, whether it always was or you just tapped the button:
                    // then this is your title's own page, with everything you keep on it.
                    val mine = library.titles.firstOrNull { it.sourceId == dest.found.sourceId }

                    // The search already knew its name and artwork; this is the second
                    // call, for the episodes, the cast and the rest. The page draws from
                    // what the search gave us until it lands, so it is never blank.
                    var full by remember(dest.found.sourceId) {
                        mutableStateOf(dest.found)
                    }
                    LaunchedEffect(dest.found.sourceId) {
                        full = runCatching { Lookup.detail(dest.found) }.getOrElse { full }
                    }
                    val preview = remember(full) {
                        full.toTitle(library.titles.map { it.id }.toSet())
                    }

                    // One screen, whether or not it is yours yet -- not two.
                    //
                    // Adding used to rewrite this entry of the stack into [Dest.OneTitle],
                    // which is a different branch of the router under an AnimatedContent
                    // keyed on the destination. So tapping "Add to my list" tore this page
                    // down, cross-faded, and built a different one: the artwork blinked, the
                    // scroll jumped to the top, and the button did not become anything, it
                    // was replaced. Keeping one call site means only the arguments change,
                    // and the parts that differ animate in place.
                    val shown = mine ?: preview
                    TitleScreen(
                        title = shown,
                        library = library,
                        today = today,
                        saved = mine != null,
                        onAddToLibrary = { edit { it.add(preview) } },
                        onBack = { pop() },
                        onPerson = { who -> push(Dest.Add(who)) },
                        onSeen = { n -> mine?.let { m -> edit { it.setSeen(m.id, n, today) } } },
                        onSeenTo = { n -> mine?.let { m -> edit { it.setSeenTo(m.id, n, today) } } },
                        onToggleFilm = { mine?.let { m -> edit { it.toggleFilm(m.id, today) } } },
                        onStatus = { s -> mine?.let { m -> edit { it.setStatus(m.id, s) } } },
                        onRate = { r -> mine?.let { m -> edit { it.setRating(m.id, r) } } },
                        onWhere = { w -> mine?.let { m -> edit { it.setWhere(m.id, w) } } },
                        onAddToList = { n -> mine?.let { m -> edit { it.addToList(m.id, n) } } },
                        onRemoveFromList = { n ->
                            mine?.let { m -> edit { it.removeFromList(m.id, n) } }
                        },
                        onRemind = { on ->
                            mine?.let { m ->
                                if (on) wantReminder()
                                edit { it.setRemind(m.id, on) }
                            }
                        },
                        onRemove = { mine?.let { m -> edit { it.remove(m.id) }; pop() } },
                    )
                }

                Dest.MyList -> ListScreen(
                    library = library,
                    today = today,
                    onBack = { pop() },
                    onOpen = { push(Dest.OneTitle(it)) },
                    onAdd = { push(Dest.Add()) },
                    scroll = scrollFor("list"),
                )

                is Dest.Add -> AddScreen(
                    library = library,
                    startWith = dest.query,
                    // Written back onto this entry in the stack, so going to a title and
                    // returning lands on the same search rather than an empty box.
                    onQuery = { q -> stack[stack.lastIndex] = Dest.Add(q) },
                    onBack = { pop() },
                    onOpen = { push(Dest.OneTitle(it)) },
                    onPeek = { f -> push(Dest.Peek(f)) },
                    // Stays here. Adding from a list of results is usually adding several,
                    // and being thrown to the road after each one meant finding the search
                    // again every time. The row says "On your list" and the results hold.
                    onAdd = { t -> edit { it.add(t) } },
                    onByHand = { push(Dest.ByHand) },
                    onImport = { push(Dest.Import) },
                    scroll = scrollFor("add"),
                    found = lastSearch,
                    onFound = { q, r -> lastSearch = q to r },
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
                ) { made, watched ->
                    edit { lib ->
                        made.fold(lib) { acc, t -> acc.add(t) }
                            .let { it.copy(events = it.events + watched) }
                    }
                    home()
                    push(Dest.MyList)
                    // A pasted list is names and nothing else, and until this it stayed that
                    // way: painted covers, "1 episode, none out", and no id, so not even the
                    // check button could reach it. Looking them up is not an extra feature
                    // somebody has to find afterwards, it is the rest of importing, so it
                    // starts here and fills the list in as the answers arrive.
                    scope.launch {
                        // The add above is still on its way to disk, and the sweep reads the
                        // library back on every write, so it waits until the titles are
                        // actually there. Without this the first batch merges into a library
                        // that has never heard of them and finds nothing to update.
                        withTimeoutOrNull(5_000) {
                            store.library.first { lib ->
                                made.all { m -> lib.titles.any { it.id == m.id } }
                            }
                        }
                        fillIn(made)
                    }
                }

                Dest.Week -> WeekScreen(
                    library = library,
                    today = today,
                    onBack = { pop() },
                    onOpen = { push(Dest.OneTitle(it)) },
                )

                Dest.Stats -> StatsScreen(
                    library, today,
                    onDiary = { push(Dest.Diary) },
                ) { pop() }

                Dest.Diary -> DiaryScreen(
                    library = library,
                    today = today,
                    onBack = { pop() },
                    onOpen = { push(Dest.OneTitle(it)) },
                )

                Dest.Settings -> SettingsScreen(
                    library = library,
                    settings = settings,
                    version = BuildConfig.VERSION_NAME,
                    onBack = { pop() },
                    onAppearance = { push(Dest.Appearance) },
                    onImport = { push(Dest.Import) },
                    onAbout = { push(Dest.About) },
                    // Signed in, Backup is a screen with things on it. Signed out, it is one
                    // question, and a sheet asks it without taking Settings away.
                    onSync = { if (marks.session != null) push(Dest.Sync) else openSignIn() },
                    onTint = { on -> scope.launch { store.setTintFromRoad(on) } },
                    onReminders = { on ->
                        if (on) wantReminder()
                        scope.launch { store.setReminders(on) }
                        Reminders.reschedule(context, library, on, today)
                    },
                    onSpoilers = { on -> scope.launch { store.setHideSpoilers(on) } },
                    onPosters = { on -> scope.launch { store.setShowPosters(on) } },
                    onCheckEpisodes = { checkEpisodes() },
                    checkBusy = checkBusy,
                    checkNote = checkNote,
                    onErase = {
                        Reminders.reschedule(context, library, false, today)
                        scope.launch { store.eraseLibrary(); RoadWidget.refresh(context) }
                        home()
                    },
                    exportJson = { store.exportJson(library) },
                    syncEmail = marks.session?.email,
                )

                Dest.Sync -> SyncScreen(
                    ui = SyncUi(
                        configured = Cloud.configured,
                        email = marks.session?.email,
                        lastSynced = marks.lastSyncedAt?.let {
                            java.text.DateFormat.getDateTimeInstance(
                                java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT,
                            ).format(java.util.Date(it))
                        },
                        busy = syncBusy,
                        message = syncNote,
                        failed = syncFailed,
                    ),
                    onBack = { pop() },
                    onSignIn = { openSignIn() },
                    onSyncNow = { syncNow() },
                    onSignOut = {
                        scope.launch { store.setSession(null) }
                        codeSentTo = null
                        say("Signed out. The list on this phone is untouched.")
                        pop()
                    },
                    onDeleteBackup = {
                        val session = marks.session ?: return@SyncScreen
                        syncBusy = true; say(null)
                        scope.launch {
                            Cloud.forget(session)
                                .onSuccess {
                                    store.setSession(null)
                                    say("The copy on the server is gone")
                                    pop()
                                }
                                .onFailure { say(it.message ?: "Could not delete it", true) }
                            syncBusy = false
                        }
                    },
                )

                // The widget takes its colours from these three, so each one has to tell it
                // to redraw. Without that, turning the app light left a dark widget sitting on
                // the home screen until something else happened to refresh it.
                Dest.Appearance -> AppearanceScreen(
                    settings = settings,
                    onBack = { pop() },
                    onAccent = { a ->
                        scope.launch { store.setAccent(a); RoadWidget.refresh(context) }
                    },
                    onDark = { d ->
                        scope.launch { store.setDark(d); RoadWidget.refresh(context) }
                    },
                    onFollowSystem = { f ->
                        scope.launch { store.setFollowSystem(f); RoadWidget.refresh(context) }
                    },
                )

                Dest.About -> AboutScreen(BuildConfig.VERSION_NAME) { pop() }
            }
        }

        signInSheet()
    }
}
