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
                    composable("today") { TodayScreen(pad, onGrow = { nav.navigate(it) }, onSettings = { nav.navigate("settings") }, onReview = { nav.goTab("review") }, onLearn = { nav.goTab("learn") }) }
                    composable("learn") { LearnScreen(pad, onOpen = { nav.navigate(it) { launchSingleTop = true } }, onNote = { nav.navigate("note") }, onPhoto = { nav.navigate("photo") }, onVideo = { nav.navigate("video/$it") }) }
                    composable("review") { ReviewScreen(pad, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("friends") { FriendsScreen(pad, onSettings = { nav.navigate("settings") }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("you") { YouScreen(pad, onSettings = { nav.navigate("settings") }, onReport = { nav.navigate("report") }, onYear = { nav.navigate("year") }, onResults = { nav.navigate("results") }, onCalm = { nav.navigate("calm") }, onLetter = { nav.navigate("letter") { launchSingleTop = true } }) }
                    composable("hall") { HallScreen("", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("hall/{id}") { e -> HallScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("confidence/{id}") { e -> ConfidenceScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("sleep") { SleepScreen(onBack = { nav.popBackStack() }) }
                    composable("parking") { ParkingScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("letter") { LetterScreen(onBack = { nav.popBackStack() }) }
                    composable("pictures") { PicturesScreen("", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("picturesfor/{exam}") { e -> PicturesScreen(e.arguments?.getString("exam") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("picture/{id}") { e -> PictureEditScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("picturequiz/{id}") { e -> PictureQuizScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("duels") { DuelsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("duelnew/{friend}") { e -> DuelNewScreen(e.arguments?.getString("friend") ?: "", onBack = { nav.popBackStack() }) }
                    composable("duel/{id}") { e -> DuelScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("sprint") { SprintScreen(onBack = { nav.popBackStack() }) }
                    composable("crossword") { CrosswordScreen(onBack = { nav.popBackStack() }) }
                    composable("mindmaps") { MindMapsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("mindmap/{id}") { e -> MindMapScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("fastread") { FastReadScreen(onBack = { nav.popBackStack() }) }
                    composable("maths") { MathsScreen(onBack = { nav.popBackStack() }) }
                    composable("essays") { EssaysScreen(onBack = { nav.popBackStack() }) { nav.navigate("essay/$it") { launchSingleTop = true } } }
                    composable("essay/{id}") { e -> (e.arguments?.getString("id")?.toLongOrNull() ?: 0L).let { id -> EssayScreen(id, onBack = { nav.popBackStack() }) { nav.navigate("essaywrite/$id") { launchSingleTop = true } } } }
                    composable("essaywrite/{id}") { e -> EssayWriteScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("speak") { SpeakScreen(onBack = { nav.popBackStack() }) }
                    composable("dayuse") { DayUseScreen(onBack = { nav.popBackStack() }) }
                    composable("tags") { TagsScreen(onBack = { nav.popBackStack() }) }
                    composable("yours/{page}") { e -> YoursScreen(e.arguments?.getString("page").orEmpty(), onBack = { nav.popBackStack() }) }
                    composable("pc") { PcScreen(onBack = { nav.popBackStack() }) }
                    composable("calmhome") { CalmHomeScreen(onBack = { nav.popBackStack() }) }
                    composable("studyfilm") { StudyFilmScreen(onBack = { nav.popBackStack() }, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("inbox") { InboxScreen(onBack = { nav.popBackStack() }) }
                    composable("markwork") { MarkWorkScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("timetablephoto") { TimetablePhotoScreen(onBack = { nav.popBackStack() }) }
                    composable("anki") { AnkiScreen(onBack = { nav.popBackStack() }, onOpen = { if (it == "review") nav.leaveToReview() else nav.navigate(it) { launchSingleTop = true } }) }
                    composable("calendarplan") { CalendarPlanScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("livetimer") { LiveTimerScreen(onBack = { nav.popBackStack() }) }
                    composable("places") { PlacesScreen(onBack = { nav.popBackStack() }) }
                    composable("health") { HealthScreen(onBack = { nav.popBackStack() }) { nav.navigate(it) { launchSingleTop = true } } }
                    composable("graph") { GraphScreen(onBack = { nav.popBackStack() }) }
                    composable("qr") { QrScreen(onBack = { nav.popBackStack() }, onOpen = { r -> if (r == "review") nav.leaveToReview() else nav.navigate(r) { launchSingleTop = true } }) }
                    composable("photoday") { PhotoDayScreen(onBack = { nav.popBackStack() }) }
                    composable("recorder") { RecorderScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("recording/{id}") { e -> RecordingScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("deskclock") { DeskClockScreen(onBack = { nav.popBackStack() }) }
                    composable("nightsky") { NightSkyScreen(onBack = { nav.popBackStack() }) }
                    composable("music") { MusicScreen(onBack = { nav.popBackStack() }) }
                    composable("match") { MatchScreen(onBack = { nav.popBackStack() }) }
                    composable("palaces") { PalacesScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("palace/{id}") { e -> PalaceScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("mnemonic") { MnemonicScreen(onBack = { nav.popBackStack() }) }
                    composable("results") { ResultsScreen(onBack = { nav.popBackStack() }) }
                    composable("report") { ReportScreen(onBack = { nav.popBackStack() }) }
                    composable("grow") { GrowScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("coach") { CoachScreen(onBack = { nav.popBackStack() }, onSettings = { nav.navigate("settings") }) }
                    composable("calm") { CalmScreen(onBack = { nav.popBackStack() }) }
                    composable("pro") { ProScreen(onBack = { nav.popBackStack() }) }
                    composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }, onLetter = { nav.navigate("letter") { launchSingleTop = true } }) }
                    composable("settings/{sec}") { e -> SettingsScreen(onBack = { nav.popBackStack() }, start = e.arguments?.getString("sec"), onLetter = { nav.navigate("letter") { launchSingleTop = true } }) }
                    composable("study") { StudyScreen(onBack = { nav.popBackStack() }, onSettings = { nav.navigate("settings/STUDY") }, onOpen = { r -> if (TABS.any { it.route == r }) nav.goTab(r) else nav.navigate(r) { launchSingleTop = true } }) }
                    composable("garden") { GardenScreen(onBack = { nav.popBackStack() }, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("jar") { JarScreen(onBack = { nav.popBackStack() }, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("wallpaper") { WallpaperScreen(onBack = { nav.popBackStack() }, onExam = { nav.navigate("exam") { launchSingleTop = true } }) }
                    composable("facedown") { FaceDownScreen(onBack = { nav.popBackStack() }) }
                    composable("ritual") { RitualScreen(onBack = { nav.popBackStack() }, onStudy = { if (!nav.popBackStack("study", false)) nav.navigate("study") { launchSingleTop = true } }) }
                    composable("moves") { BreakMovesScreen(onBack = { nav.popBackStack() }) }
                    composable("plan") { PlanScreen(onBack = { nav.popBackStack() }) }
                    composable("exam") { NewExamScreen(onBack = { nav.popBackStack() }, onDone = { id -> nav.navigate("exam/$id") { popUpTo("exam") { inclusive = true } } }) }
                    composable("exam/{id}") { e -> ExamScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) nav.navigate(r) { launchSingleTop = true } }) }
                    composable("photo") { PhotoScreen(null, onBack = { nav.popBackStack() }) }
                    composable("photo/{exam}") { e -> PhotoScreen(e.arguments?.getString("exam"), onBack = { nav.popBackStack() }) }
                    composable("test") { TestScreen("", onBack = { nav.popBackStack() }) { nav.leaveToReview() } }
                    composable("test/{exam}") { e -> TestScreen(e.arguments?.getString("exam") ?: "", onBack = { nav.popBackStack() }) { nav.leaveToReview() } }
                    composable("listen") { ListenScreen(onBack = { nav.popBackStack() }) }
                    composable("timetable") { TimetableScreen(onBack = { nav.popBackStack() }, onStudy = { nav.navigate("study") { launchSingleTop = true } }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("homework") { HomeworkScreen(onBack = { nav.popBackStack() }, onStudy = { nav.navigate("study") { launchSingleTop = true } }) }
                    composable("blurt/{id}") { e -> BlurtScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("week") { WeekScreen(onBack = { nav.popBackStack() }, onShare = { nav.navigate("timeline") { launchSingleTop = true } }) }
                    composable("timeline") { TimelineScreen(onBack = { nav.popBackStack() }) }
                    composable("kit/{id}") { e -> KitScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("morning/{id}") { e -> MorningScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("reread/{id}") { e -> RereadScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("grades/{id}") { e -> GradesScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("bosses") { BossesScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("boss/{id}") { e -> BossScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) nav.navigate(r) { launchSingleTop = true } }) }
                    composable("ready/{id}") { e -> ReadyScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("cheatsheet/{id}") { e -> CheatSheetScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("paper/{id}") { e -> PaperScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("mistakes/{id}") { e -> MistakesScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("lights/{id}") { e -> LightsScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) nav.navigate(r) { launchSingleTop = true } }) }
                    composable("ask") { AskScreen("", onBack = { nav.popBackStack() }) }
                    composable("ask/{id}") { e -> AskScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("cram/{id}") { e -> CramScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("warmup/{id}") { e -> WarmupScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) }) }
                    composable("hard") { HardScreen(onBack = { nav.popBackStack() }) }
                    composable("saved-search/{id}") { e ->
                        val id=e.arguments?.getString("id").orEmpty()
                        FindScreen(onBack={nav.popBackStack()},onOpen={nav.navigate(it)},initial=com.lockedin.morning.learn.Workflows.local.getString("search."+id,"").orEmpty())
                    }
                    composable("find") { FindScreen(onBack = { nav.popBackStack() }, onOpen = { r -> if (TABS.any { it.route == r }) nav.goTab(r) else nav.navigate(r) { launchSingleTop = true } }) }
                    composable("card/{id}") { e -> CardsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) }, start = e.arguments?.getString("id")?.toLongOrNull() ?: 0L) }
                    composable("cards") { CardsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) }) }
                    composable("newcard") { NewCardScreen(onBack = { nav.popBackStack() }) }
                    composable("waitbuy") { WaitBuyScreen(onBack = { nav.popBackStack() }) }
                    composable("touch") { TouchScreen(onBack = { nav.popBackStack() }) }
                    composable("bag") { BagScreen(onBack = { nav.popBackStack() }) }
                    composable("winddown") { WindDownScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("sleepsound") { SleepSoundScreen(onBack = { nav.popBackStack() }) }
                    composable("head") { HeadScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("good") { GoodScreen(onBack = { nav.popBackStack() }) }
                    composable("routine") { RoutineScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("move") { MoveScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("water") { WaterScreen(onBack = { nav.popBackStack() }) }
                    composable("interval") { IntervalScreen(onBack = { nav.popBackStack() }) }
                    composable("outside") { OutsideScreen(onBack = { nav.popBackStack() }) }
                    composable("sitting") { SittingScreen(onBack = { nav.popBackStack() }) }
                    composable("meals") { MealsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("mymeals") { MyMealsScreen(onBack = { nav.popBackStack() }) }
                    composable("shopping") { ShoppingScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("household") { HouseholdScreen(onBack = { nav.popBackStack() }) }
                    composable("cooktimers") { CookTimersScreen(onBack = { nav.popBackStack() }) }
                    composable("chores") { ChoresScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("books") { BooksScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("book/{id}") { e -> BookScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("challenges") { ChallengesScreen(onBack = { nav.popBackStack() }) }
                    composable("life") { LifeHubScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("money") { MoneyScreen(0, onBack = { nav.popBackStack() }) }
                    composable("savings") { MoneyScreen(1, onBack = { nav.popBackStack() }) }
                    composable("bills") { MoneyScreen(2, onBack = { nav.popBackStack() }) }
                    composable("add") { QuickAddScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("order") { InOrderScreen(onBack = { nav.popBackStack() }) }
                    composable("compare") { CompareScreen(onBack = { nav.popBackStack() }) }
                    composable("filltable") { FillTableScreen(onBack = { nav.popBackStack() }) }
                    composable("drawit") { DrawItScreen(onBack = { nav.popBackStack() }) }
                    composable("verbs") { VerbsScreen(onBack = { nav.popBackStack() }) }
                    composable("capsule") { CapsuleScreen(onBack = { nav.popBackStack() }) }
                    composable("guesstime") { GuessTimeScreen(onBack = { nav.popBackStack() }) }
                    composable("studybingo") { StudyBingoScreen(onBack = { nav.popBackStack() }) }
                    composable("atlas") { AtlasScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("atlas/{id}") { e -> RegionScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("atlas/{id}/{way}") { e -> RoundScreen(e.arguments?.getString("id") ?: "", e.arguments?.getString("way") ?: "", onBack = { nav.popBackStack() }) }
                    composable("actions") { ActionsScreen(null) { nav.popBackStack() } }
                    composable("actions/{id}") { e ->
                        ActionsScreen(e.arguments?.getString("id")) { nav.popBackStack() }
                    }
                    composable("desk/{page}") { e ->
                        Desk(e.arguments?.getString("page") ?: "home", { nav.popBackStack() }) { nav.navigate(it) }
                    }
                    composable("studio-videos") { StudioScreen(null, { nav.popBackStack() }, videos = true) { nav.navigate(it) } }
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
                    composable("podcast") { CastScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("podcast/{id}") { e -> CastPlayerScreen(e.arguments?.getString("id")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("stories") { StoriesScreen(onBack = { nav.popBackStack() }) }
                    composable("brief") { BriefScreen(false, onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("brief/now") { BriefScreen(true, onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("melody") { MelodyScreen(onBack = { nav.popBackStack() }) }
                    composable("numbers") { NumbersScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("numbers/{tag}/{kind}") { e -> NumbersRoundScreen(e.arguments?.getString("tag") ?: "es-ES", e.arguments?.getString("kind") ?: "", onBack = { nav.popBackStack() }) }
                    composable("talk") { TalkScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("talk/{id}") { e -> TalkRunScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("dictation") { DictationScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("dictation/{id}") { e -> DictationRoundScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("abc") { AbcScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("abc/{id}") { e -> AbcSetScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("abc/{id}/{what}") { e -> AbcLessonScreen(e.arguments?.getString("id") ?: "", e.arguments?.getString("what") ?: "next", onBack = { nav.popBackStack() }) }
                    composable("readmusic") { ReadMusicScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("readmusic/{id}") { e -> MusicRoundScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("code") { CodeScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("code/{id}") { e -> CodeTopicScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { popUpTo("code") } }) }
                    composable("owncode") { OwnCodeScreen(onBack = { nav.popBackStack() }) }
                    composable("chem") { ChemScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("chem/e/{id}") { e -> EquationScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { popUpTo("chem") } }) }
                    composable("chem/m/{id}") { e -> MoleculeScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { popUpTo("chem") } }) }
                    composable("lab") { LabScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("lab/{id}") { e -> ExperimentScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { popUpTo("lab"); launchSingleTop = true } }) }
                    composable("explainers") { ExplainersScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("explainer/{id}") { e -> ExplainerScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { r -> nav.navigate(r) { popUpTo("explainer/{id}") { inclusive = true } } }) }
                    composable("videos") { com.lockedin.morning.ui.video.VideosScreen(onBack = { nav.popBackStack() }) }
                    // A video from a search result: it plays, and the page before it stays open.
                    composable("play/{id}") { e -> LaunchedEffect(Unit) { com.lockedin.morning.ui.video.VideoActivity.open(ctx, listOf(e.arguments?.getString("id").orEmpty())); nav.popBackStack() } }
                    composable("toolbox") { ToolboxScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("tool/{id}") { e -> ToolScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("trips") { TripsScreen(onBack = { nav.popBackStack() }) }
                    composable("dates") { DatesScreen(onBack = { nav.popBackStack() }) }
                    composable("upkeep") { UpkeepScreen(onBack = { nav.popBackStack() }) }
                    composable("care") { CareScreen(onBack = { nav.popBackStack() }) }
                    composable("hobbies") { HobbiesScreen(onBack = { nav.popBackStack() }) }
                    composable("tidy") { TidyScreen(onBack = { nav.popBackStack() }) }
                    composable("hours") { HoursScreen(onBack = { nav.popBackStack() }) }
                    composable("explain") { ExplainScreen("", onBack = { nav.popBackStack() }) { nav.leaveToReview() } }
                    composable("explain/{id}") { e -> ExplainScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) { nav.leaveToReview() } }
                    composable("teach") { TeachScreen("", onBack = { nav.popBackStack() }) { nav.leaveToReview() } }
                    composable("teach/{id}") { e -> TeachScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) { nav.leaveToReview() } }
                    composable("year") { YearScreen(onBack = { nav.popBackStack() }) }
                    composable("texts") { TextsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }) }
                    composable("newtext") { NewTextScreen(onBack = { nav.popBackStack() }, onDone = { id -> nav.navigate("text/$id") { popUpTo("newtext") { inclusive = true } } }) }
                    composable("text/{id}") { e -> TextScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("recall/{t}") { e -> RecallScreen(e.arguments?.getString("t")?.toLongOrNull() ?: 0L, onBack = { nav.popBackStack() }) }
                    composable("video/{id}") { e -> VideoScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) { launchSingleTop = true } }, onQuiz = { nav.navigate("quiz/${e.arguments?.getString("id")}") }) }
                    composable("quiz/{id}") { e -> QuizScreen(e.arguments?.getString("id") ?: "", onBack = { nav.popBackStack() }) }
                    composable("note") { NoteScreen(onBack = { nav.popBackStack() }, onDone = { id -> nav.navigate("video/$id") { popUpTo("note") { inclusive = true } } }) }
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
