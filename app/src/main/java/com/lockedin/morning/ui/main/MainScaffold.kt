package com.lockedin.morning.ui.main

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lockedin.morning.ui.theme.LocalStage
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.video.Guide
import com.lockedin.morning.ui.video.GuideLayer
import com.lockedin.morning.ui.video.guideTouch
import com.lockedin.morning.ui.toolbox.ToolScreen
import com.lockedin.morning.ui.toolbox.ToolboxScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("today", "Today", Icons.Rounded.WbSunny),
    Tab("review", "Study", Icons.Rounded.School),
    Tab("learn", "Learn", Icons.Rounded.PlayCircle),
    Tab("friends", "Friends", Icons.Rounded.Group),
    Tab("you", "You", Icons.Rounded.Insights),
)

fun NavHostController.goTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** From a page that is on top of another one. [goTab] alone would bring the page back, if it was opened from Review. */
private fun NavHostController.leaveToReview() { if (!popBackStack("review", false)) { popBackStack(); goTab("review") } }

@Composable
fun MainScaffold() {
    val nav = rememberNavController()
    val still = com.lockedin.morning.ui.theme.LowMotion.current
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "today"
    com.lockedin.morning.core.Practice.at = route
    LaunchedEffect(route) { com.lockedin.morning.learn.Trail.visitPage(route) }
    val hidden=com.lockedin.morning.ui.theme.watch { com.lockedin.morning.App.settings.hiddenTabs }
    val showBar = TABS.any { it.route == route }
    LaunchedEffect(route) { com.lockedin.morning.guard.RecoveryLog.screen(route) }
    val pending by MainActivity.openRoute.collectAsState()
    // The route with its values, for example video/abc.
    val here = androidx.compose.runtime.remember(entry) { entry?.destination?.route?.let { r -> Regex("\\{(\\w+)\\}").replace(r) { m -> java.util.regex.Matcher.quoteReplacement(entry?.arguments?.getString(m.groupValues[1]).orEmpty()).replace("\\", "") } } ?: "today" }
    LaunchedEffect(here) { val w = com.lockedin.morning.learn.way.Way; w.load(); if (!com.lockedin.morning.core.Practice.on) w.put(w.visit(w.now, here, com.lockedin.morning.core.Time.now(), w.because)); w.because = "" }
    val rootView = androidx.compose.ui.platform.LocalView.current
    var asked by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var sure by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    asked?.let { r -> com.lockedin.morning.ui.way.LeaveEditor(r, { asked = null }) { asked = null; sure = r; MainActivity.openRoute.value = r } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    com.lockedin.morning.ui.film.ReasonDialog()
    androidx.compose.runtime.LaunchedEffect(Unit) { androidx.compose.runtime.withFrameNanos {}; com.lockedin.morning.core.Vault.firstFrame() }
    var news by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(WhatsNew.pending(com.lockedin.morning.core.Updater.currentBuild(ctx))) }
    news?.let { (notes, tour) ->
        WhatsNewDialog(notes, tour) {
            com.lockedin.morning.App.settings.seenBuild = com.lockedin.morning.core.Updater.currentBuild(ctx)
            news = null
        }
    }
    // One popup at a time: the crash report comes after "What's new".
    if (news == null) CrashDialog()
    LaunchedEffect(pending) {
        var r = pending ?: return@LaunchedEffect
        // "Show me on my screen": the page of the video, and the hand on it.
        if (r.startsWith("guide/")) r = Guide.start(ctx, r.removePrefix("guide/")).orEmpty()
        // Only now: a new value stops this effect, and the guide has to read its script first.
        MainActivity.openRoute.value = null
        if (r.isEmpty()) return@LaunchedEffect
        // A link from outside must not close a text that you write now.
        if (sure != r && com.lockedin.morning.ui.ease.writing(rootView)) { asked = r; return@LaunchedEffect }
        sure = null
        // The page is open already. A new copy of it would stop what it does now, for example open a file.
        if (nav.currentDestination?.route == r) return@LaunchedEffect
        // The name can come from another app or from an old shortcut: a page that does not exist opens nothing.
        if (TABS.any { it.route == r }) nav.goTab(r)
        else try { nav.navigate(r) { launchSingleTop = true } } catch (e: IllegalArgumentException) { android.util.Log.w("Nav", "No page: $r") }
    }
    val guide = Guide.now
    val small = LocalStage.current
    val far = with(androidx.compose.ui.platform.LocalDensity.current) { com.lockedin.morning.learn.ease.Ease.now.slide.dp.roundToPx() }
    com.lockedin.morning.ui.ease.EaseLayer({ MainActivity.openRoute.value = it }, { if (!showBar) com.lockedin.morning.ui.way.WayBar(here) { MainActivity.openRoute.value = it } }) { com.lockedin.morning.ui.theme.Box(Modifier.fillMaxSize().guideTouch()) {
        CompositionLocalProvider(LocalStage provides (small ?: guide?.stage)) {
            RoomWatch(onCards = route == "today" || route == "study" || route == "friends")
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (showBar) NavigationBar(
                        modifier = Modifier.clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                        containerColor = extra.card, tonalElevation = 0.dp
                    ) {
                        TABS.filter{it.route !in hidden || it.route=="today" || it.route==route}.forEach { t ->
                            val selected = t.route == route
                            val zoom = animateFloatAsState(if (selected) 1.08f else 1f, tween(if (still) 0 else 170), label = "tab")
                            NavigationBarItem(
                                selected = selected,
                                onClick = { com.lockedin.morning.App.settings.lastTab=t.route; if (!selected) nav.goTab(t.route) },
                                icon = { Icon(t.icon, contentDescription = null, modifier = Modifier.graphicsLayer {
                                    scaleX = zoom.value
                                    scaleY = zoom.value
                                }) },
                                label = { Text(com.lockedin.morning.learn.Workflows.local.getString("tab."+t.route,"").orEmpty().ifBlank{t.label},maxLines=1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = extra.muted, unselectedTextColor = extra.muted,
                                ),
                            )
                        }
                    }
                },
            ) { pad ->
              com.lockedin.morning.ui.theme.Box(Modifier.fillMaxSize()) {
                NavHost(
                    nav, startDestination = "today", modifier = Modifier.fillMaxSize(),
                    enterTransition = { if (still) EnterTransition.None else fadeIn(tween(115)) + slideInHorizontally(tween(140)) { minOf(it / 16, far) } },
                    exitTransition = { if (still) ExitTransition.None else fadeOut(tween(90)) + slideOutHorizontally(tween(115)) { -minOf(it / 26, far) } },
                    popEnterTransition = { if (still) EnterTransition.None else fadeIn(tween(115)) + slideInHorizontally(tween(140)) { -minOf(it / 26, far) } },
                    popExitTransition = { if (still) ExitTransition.None else fadeOut(tween(85)) + slideOutHorizontally(tween(115)) { minOf(it / 16, far) } },
                ) {
                    val back: () -> Unit = { nav.popBackStack() }
                    val open: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
                    composable("today") { TodayScreen(pad, onGrow = { nav.navigate(it) }, onSettings = { nav.navigate("settings") }, onReview = { nav.goTab("review") }, onLearn = { nav.goTab("learn") }) }
                    composable("learn") { LearnScreen(pad, onOpen = open, onNote = { nav.navigate("note") }, onPhoto = { nav.navigate("photo") }, onVideo = { nav.navigate("video/$it") }) }
                    composable("review") { ReviewScreen(pad, onOpen = open) }
                    composable("friends") { FriendsScreen(pad, onSettings = { nav.navigate("settings") }, onOpen = open) }
                    composable("you") { YouScreen(pad, onSettings = { nav.navigate("settings") }, onReport = { nav.navigate("report") }, onYear = { nav.navigate("year") }, onResults = { nav.navigate("results") }, onCalm = { nav.navigate("calm") }, onLetter = { nav.navigate("letter") { launchSingleTop = true } }) }
                    composable("hall") { HallScreen("", onBack = back, onOpen = open) }
                    composable("hall/{id}") { e -> HallScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("confidence/{id}") { e -> ConfidenceScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("sleep") { SleepScreen(onBack = back) }
                    composable("parking") { ParkingScreen(onBack = back, onOpen = open) }
                    composable("letter") { LetterScreen(onBack = back) }
                    composable("pictures") { PicturesScreen("", onBack = back, onOpen = open) }
                    composable("picturesfor/{exam}") { e -> PicturesScreen(e.arguments?.getString("exam") ?: "", onBack = back, onOpen = open) }
                    composable("picture/{id}") { e -> PictureEditScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back, onOpen = open) }
                    composable("picturequiz/{id}") { e -> PictureQuizScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("duels") { DuelsScreen(onBack = back, onOpen = open) }
                    composable("duelnew/{friend}") { e -> DuelNewScreen(e.arguments?.getString("friend") ?: "", onBack = back) }
                    composable("duel/{id}") { e -> DuelScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("sprint") { SprintScreen(onBack = back) }
                    composable("crossword") { CrosswordScreen(onBack = back) }
                    composable("mindmaps") { MindMapsScreen(onBack = back, onOpen = open) }
                    composable("mindmap/{id}") { e -> MindMapScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("fastread") { FastReadScreen(onBack = back) }
                    composable("maths") { MathsScreen(onBack = back) }
                    composable("essays") { EssaysScreen(onBack = back) { nav.navigate("essay/$it") { launchSingleTop = true } } }
                    composable("essay/{id}") { e -> (e.arguments?.getString("id")?.toLongOrNull() ?: 0L).let { id -> EssayScreen(id, onBack = back) { nav.navigate("essaywrite/$id") { launchSingleTop = true } } } }
                    composable("essaywrite/{id}") { e -> EssayWriteScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("speak") { SpeakScreen(onBack = back) }
                    composable("dayuse") { DayUseScreen(onBack = back) }
                    composable("tags") { TagsScreen(onBack = back) }
                    composable("yours/{page}") { e -> YoursScreen(e.arguments?.getString("page").orEmpty(), onBack = back) }
                    composable("pc") { PcScreen(onBack = back) }
                    composable("calmhome") { CalmHomeScreen(onBack = back) }
                    composable("studyfilm") { StudyFilmScreen(onBack = back, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("inbox") { InboxScreen(onBack = back) }
                    composable("markwork") { MarkWorkScreen(onBack = back, onOpen = open) }
                    composable("timetablephoto") { TimetablePhotoScreen(onBack = back) }
                    composable("anki") { AnkiScreen(onBack = back, onOpen = { if (it == "review") nav.leaveToReview() else nav.navigate(it) { launchSingleTop = true } }) }
                    composable("calendarplan") { CalendarPlanScreen(onBack = back, onOpen = open) }
                    composable("livetimer") { LiveTimerScreen(onBack = back) }
                    composable("places") { PlacesScreen(onBack = back) }
                    composable("health") { HealthScreen(onBack = back) { nav.navigate(it) { launchSingleTop = true } } }
                    composable("graph") { GraphScreen(onBack = back) }
                    composable("qr") { QrScreen(onBack = back, onOpen = { r -> if (r == "review") nav.leaveToReview() else nav.navigate(r) { launchSingleTop = true } }) }
                    composable("photoday") { PhotoDayScreen(onBack = back) }
                    composable("recorder") { RecorderScreen(onBack = back, onOpen = open) }
                    composable("recording/{id}") { e -> RecordingScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("deskclock") { DeskClockScreen(onBack = back) }
                    composable("nightsky") { NightSkyScreen(onBack = back) }
                    composable("music") { MusicScreen(onBack = back) }
                    composable("match") { MatchScreen(onBack = back) }
                    composable("palaces") { PalacesScreen(onBack = back, onOpen = open) }
                    composable("palace/{id}") { e -> PalaceScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("mnemonic") { MnemonicScreen(onBack = back) }
                    composable("results") { ResultsScreen(onBack = back) }
                    composable("report") { ReportScreen(onBack = back) }
                    composable("grow") { GrowScreen(onBack = back, onOpen = open) }
                    composable("coach") { CoachScreen(onBack = back, onSettings = { nav.navigate("settings") }) }
                    composable("calm") { CalmScreen(onBack = back) }
                    composable("pro") { ProScreen(onBack = back) }
                    composable("settings") { SettingsScreen(onBack = back, onLetter = { nav.navigate("letter") { launchSingleTop = true } }) }
                    composable("settings/{sec}") { e -> SettingsScreen(onBack = back, start = e.arguments?.getString("sec"), onLetter = { nav.navigate("letter") { launchSingleTop = true } }) }
                    composable("study") { StudyScreen(onBack = back, onSettings = { nav.navigate("settings/STUDY") }, onOpen = { r -> if (TABS.any { it.route == r }) nav.goTab(r) else nav.navigate(r) { launchSingleTop = true } }) }
                    composable("garden") { GardenScreen(onBack = back, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("jar") { JarScreen(onBack = back, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("wallpaper") { WallpaperScreen(onBack = back, onExam = { nav.navigate("exam") { launchSingleTop = true } }) }
                    composable("facedown") { FaceDownScreen(onBack = back) }
                    composable("ritual") { RitualScreen(onBack = back, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("moves") { BreakMovesScreen(onBack = back) }
                    composable("plan") { PlanScreen(onBack = back) }
                    composable("exam") { NewExamScreen(onBack = back, onDone = { id -> nav.navigate("exam/$id") { popUpTo("exam") { inclusive = true } } }) }
                    composable("exam/{id}") { e -> ExamScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) nav.navigate(r) { launchSingleTop = true } }) }
                    composable("photo") { PhotoScreen(null, onBack = back) }
                    composable("photo/{exam}") { e -> PhotoScreen(e.arguments?.getString("exam"), onBack = back) }
                    composable("test") { TestScreen("", onBack = back) { nav.leaveToReview() } }
                    composable("test/{exam}") { e -> TestScreen(e.arguments?.getString("exam") ?: "", onBack = back) { nav.leaveToReview() } }
                    composable("listen") { ListenScreen(onBack = back) }
                    composable("timetable") { TimetableScreen(onBack = back, onStudy = { nav.navigate("study") { launchSingleTop = true } }, onOpen = open) }
                    composable("homework") { HomeworkScreen(onBack = back, onStudy = { nav.navigate("study") { launchSingleTop = true } }) }
                    composable("blurt/{id}") { e -> BlurtScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("week") { WeekScreen(onBack = back, onShare = { nav.navigate("timeline") { launchSingleTop = true } }) }
                    composable("timeline") { TimelineScreen(onBack = back) }
                    composable("kit/{id}") { e -> KitScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("morning/{id}") { e -> MorningScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("reread/{id}") { e -> RereadScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("grades/{id}") { e -> GradesScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("bosses") { BossesScreen(onBack = back, onOpen = open) }
                    composable("boss/{id}") { e -> BossScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) nav.navigate(r) { launchSingleTop = true } }) }
                    composable("ready/{id}") { e -> ReadyScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("cheatsheet/{id}") { e -> CheatSheetScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("paper/{id}") { e -> PaperScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("mistakes/{id}") { e -> MistakesScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("lights/{id}") { e -> LightsScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) nav.navigate(r) { launchSingleTop = true } }) }
                    composable("ask") { AskScreen("", onBack = back) }
                    composable("ask/{id}") { e -> AskScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("cram/{id}") { e -> CramScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("warmup/{id}") { e -> WarmupScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { nav.navigate(it) }) }
                    composable("hard") { HardScreen(onBack = back) }
                    composable("saved-search/{id}") { e ->
                        val id=e.arguments?.getString("id").orEmpty()
                        FindScreen(onBack={nav.popBackStack()},onOpen={nav.navigate(it)},initial=com.lockedin.morning.learn.Workflows.local.getString("search."+id,"").orEmpty())
                    }
                    composable("find") { FindScreen(onBack = back, onOpen = { r -> if (TABS.any { it.route == r }) nav.goTab(r) else nav.navigate(r) { launchSingleTop = true } }) }
                    composable("card/{id}") { e -> CardsScreen(onBack = back, onOpen = { nav.navigate(it) }, start = e.arguments?.getString("id")?.toLongOrNull() ?: 0L) }
                    composable("cards") { CardsScreen(onBack = back, onOpen = { nav.navigate(it) }) }
                    composable("newcard") { NewCardScreen(onBack = back) }
                    composable("waitbuy") { WaitBuyScreen(onBack = back) }
                    composable("touch") { TouchScreen(onBack = back) }
                    composable("bag") { BagScreen(onBack = back) }
                    composable("winddown") { WindDownScreen(onBack = back, onOpen = open) }
                    composable("sleepsound") { SleepSoundScreen(onBack = back) }
                    composable("head") { HeadScreen(onBack = back, onOpen = open) }
                    composable("good") { GoodScreen(onBack = back) }
                    composable("routine") { RoutineScreen(onBack = back, onOpen = open) }
                    composable("move") { MoveScreen(onBack = back, onOpen = open) }
                    composable("water") { WaterScreen(onBack = back) }
                    composable("interval") { IntervalScreen(onBack = back) }
                    composable("outside") { OutsideScreen(onBack = back) }
                    composable("sitting") { SittingScreen(onBack = back) }
                    composable("meals") { MealsScreen(onBack = back, onOpen = open) }
                    composable("mymeals") { MyMealsScreen(onBack = back) }
                    composable("shopping") { ShoppingScreen(onBack = back, onOpen = open) }
                    composable("household") { HouseholdScreen(onBack = back) }
                    composable("cooktimers") { CookTimersScreen(onBack = back) }
                    composable("chores") { ChoresScreen(onBack = back, onOpen = open) }
                    composable("books") { BooksScreen(onBack = back, onOpen = open) }
                    composable("book/{id}") { e -> BookScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("challenges") { ChallengesScreen(onBack = back) }
                    composable("life") { LifeHubScreen(onBack = back, onOpen = open) }
                    composable("money") { MoneyScreen(0, onBack = back) }
                    composable("savings") { MoneyScreen(1, onBack = back) }
                    composable("bills") { MoneyScreen(2, onBack = back) }
                    composable("add") { QuickAddScreen(onBack = back, onOpen = open) }
                    composable("order") { InOrderScreen(onBack = back) }
                    composable("compare") { CompareScreen(onBack = back) }
                    composable("filltable") { FillTableScreen(onBack = back) }
                    composable("drawit") { DrawItScreen(onBack = back) }
                    composable("verbs") { VerbsScreen(onBack = back) }
                    composable("capsule") { CapsuleScreen(onBack = back) }
                    composable("guesstime") { GuessTimeScreen(onBack = back) }
                    composable("studybingo") { StudyBingoScreen(onBack = back) }
                    composable("atlas") { AtlasScreen(onBack = back, onOpen = open) }
                    composable("atlas/{id}") { e -> RegionScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("atlas/{id}/{way}") { e -> RoundScreen(e.arguments?.getString("id") ?: "", e.arguments?.getString("way") ?: "", onBack = back) }
                    composable("actions") { ActionsScreen(null) { nav.popBackStack() } }
                    composable("actions/{id}") { e ->
                        ActionsScreen(e.arguments?.getString("id")) { nav.popBackStack() }
                    }
                    composable("desk/{page}") { e ->
                        Desk(e.arguments?.getString("page") ?: "home", { nav.popBackStack() }) { nav.navigate(it) }
                    }
                    composable("studio-videos") { StudioScreen(null, back, videos = true) { nav.navigate(it) } }
                    composable("studio") { StudioScreen(null, { nav.popBackStack() }) { nav.navigate(it) { launchSingleTop = true } } }
                    composable("studio/{id}") { e ->
                        StudioScreen(e.arguments?.getString("id"), { nav.popBackStack() }) { to ->
                            nav.navigate(to) { popUpTo("studio/{id}") { inclusive = true } }
                        }
                    }
                    composable("discover/{tool}") { e ->
                        DiscoveryScreen(e.arguments?.getString("tool").orEmpty(), { nav.popBackStack() }) {
                            nav.navigate(it)
                        }
                    }
                    composable("podcast") { CastScreen(onBack = back, onOpen = open) }
                    composable("podcast/{id}") { e -> CastPlayerScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("stories") { StoriesScreen(onBack = back) }
                    composable("brief") { BriefScreen(false, onBack = back, onOpen = open) }
                    composable("brief/now") { BriefScreen(true, onBack = back, onOpen = open) }
                    composable("melody") { MelodyScreen(onBack = back) }
                    composable("numbers") { NumbersScreen(onBack = back, onOpen = open) }
                    composable("numbers/{tag}/{kind}") { e -> NumbersRoundScreen(e.arguments?.getString("tag") ?: "es-ES", e.arguments?.getString("kind") ?: "", onBack = back) }
                    composable("talk") { TalkScreen(onBack = back, onOpen = open) }
                    composable("talk/{id}") { e -> TalkRunScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("dictation") { DictationScreen(onBack = back, onOpen = open) }
                    composable("dictation/{id}") { e -> DictationRoundScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("abc") { AbcScreen(onBack = back, onOpen = open) }
                    composable("abc/{id}") { e -> AbcSetScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open) }
                    composable("abc/{id}/{what}") { e -> AbcLessonScreen(e.arguments?.getString("id") ?: "", e.arguments?.getString("what") ?: "next", onBack = back) }
                    composable("readmusic") { ReadMusicScreen(onBack = back, onOpen = open) }
                    composable("readmusic/{id}") { e -> MusicRoundScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("code") { CodeScreen(onBack = back, onOpen = open) }
                    composable("code/{id}") { e -> CodeTopicScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { nav.navigate(it) { popUpTo("code") } }) }
                    composable("owncode") { OwnCodeScreen(onBack = back) }
                    composable("chem") { ChemScreen(onBack = back, onOpen = open) }
                    composable("chem/e/{id}") { e -> EquationScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { nav.navigate(it) { popUpTo("chem") } }) }
                    composable("chem/m/{id}") { e -> MoleculeScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { nav.navigate(it) { popUpTo("chem") } }) }
                    composable("lab") { LabScreen(onBack = back, onOpen = open) }
                    composable("lab/{id}") { e -> ExperimentScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { nav.navigate(it) { popUpTo("lab"); launchSingleTop = true } }) }
                    composable("explainers") { ExplainersScreen(onBack = back, onOpen = open) }
                    composable("explainer/{id}") { e -> ExplainerScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = { r -> nav.navigate(r) { popUpTo("explainer/{id}") { inclusive = true } } }) }
                    composable("videos") { com.lockedin.morning.ui.video.VideosScreen(onBack = back) }
                    // A video from a search result: it plays, and the page before it stays open.
                    composable("play/{id}") { e -> LaunchedEffect(Unit) { com.lockedin.morning.ui.video.VideoActivity.open(ctx, listOf(e.arguments?.getString("id").orEmpty())); nav.popBackStack() } }
                    composable("toolbox") { ToolboxScreen(onBack = back, onOpen = open) }
                    composable("tool/{id}") { e -> ToolScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("trips") { TripsScreen(onBack = back) }
                    composable("dates") { DatesScreen(onBack = back) }
                    composable("upkeep") { UpkeepScreen(onBack = back) }
                    composable("care") { CareScreen(onBack = back) }
                    composable("hobbies") { HobbiesScreen(onBack = back) }
                    composable("tidy") { TidyScreen(onBack = back) }
                    composable("hours") { HoursScreen(onBack = back) }
                    composable("explain") { ExplainScreen("", onBack = back) { nav.leaveToReview() } }
                    composable("explain/{id}") { e -> ExplainScreen(e.arguments?.getString("id") ?: "", onBack = back) { nav.leaveToReview() } }
                    composable("teach") { TeachScreen("", onBack = back) { nav.leaveToReview() } }
                    composable("teach/{id}") { e -> TeachScreen(e.arguments?.getString("id") ?: "", onBack = back) { nav.leaveToReview() } }
                    composable("year") { YearScreen(onBack = back) }
                    composable("texts") { TextsScreen(onBack = back, onOpen = open) }
                    composable("newtext") { NewTextScreen(onBack = back, onDone = { id -> nav.navigate("text/$id") { popUpTo("newtext") { inclusive = true } } }) }
                    composable("text/{id}") { e -> TextScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("recall/{t}") { e -> RecallScreen(e.arguments?.getString("t")?.toLongOrNull() ?: 0L, onBack = back) }
                    composable("video/{id}") { e -> VideoScreen(e.arguments?.getString("id") ?: "", onBack = back, onOpen = open, onQuiz = { nav.navigate("quiz/${e.arguments?.getString("id")}") }) }
                    composable("quiz/{id}") { e -> QuizScreen(e.arguments?.getString("id") ?: "", onBack = back) }
                    composable("note") { NoteScreen(onBack = back, onDone = { id -> nav.navigate("video/$id") { popUpTo("note") { inclusive = true } } }) }
                }
                // Opaque strip under the status bar so scrolled content never overlaps the clock.
                if (route != "today" && route != "you" && route != "explainer/{id}") androidx.compose.foundation.layout.Spacer(
                    Modifier.fillMaxWidth()
                        .windowInsetsTopHeight(androidx.compose.foundation.layout.WindowInsets.statusBars)
                        .background(MaterialTheme.colorScheme.background),
                )
              }
            }
        }
        guide?.let { g -> key(g) { GuideLayer(g, ownStage = small == null) { MainActivity.openRoute.value = it } } }
    }
}
}
