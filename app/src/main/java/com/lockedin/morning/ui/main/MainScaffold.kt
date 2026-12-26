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
import androidx.navigation.createGraph
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.ComposeNavigatorDestinationBuilder
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
    val visited = rememberSaveable { arrayListOf<String>() }
    val pages = remember(nav) { SecondaryPages(nav, visited) }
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
        else try { pages.navigate(r) { launchSingleTop = true } } catch (e: IllegalArgumentException) { android.util.Log.w("Nav", "No page: $r") }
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
                // Retain the exact graph (and destination parents) across Scaffold
                // recompositions. Only padding changes when the bottom bar disappears.
                val padding by androidx.compose.runtime.rememberUpdatedState(pad)
                val graph = remember(nav) {
                    nav.createGraph(startDestination = "today") {
                        val open = pages.open
                        composable("today") { TodayScreen(padding, onGrow = { pages.navigate(it) }, onSettings = { pages.navigate("settings") }, onReview = { nav.goTab("review") }, onLearn = { nav.goTab("learn") }) }
                        composable("learn") { LearnScreen(padding, onOpen = open, onNote = { pages.navigate("note") }, onPhoto = { pages.navigate("photo") }, onVideo = { pages.navigate("video/$it") }) }
                        composable("review") { ReviewScreen(padding, onOpen = open) }
                        composable("friends") { FriendsScreen(padding, onSettings = { pages.navigate("settings") }, onOpen = open) }
                        composable("you") { YouScreen(padding, onSettings = { pages.navigate("settings") }, onReport = { pages.navigate("report") }, onYear = { pages.navigate("year") }, onResults = { pages.navigate("results") }, onCalm = { pages.navigate("calm") }, onLetter = { pages.navigate("letter") { launchSingleTop = true } }) }
                        pages.restore(this)
                    }
                }
                NavHost(
                    nav, graph, modifier = Modifier.fillMaxSize(),
                    enterTransition = { if (still) EnterTransition.None else fadeIn(tween(115)) + slideInHorizontally(tween(140)) { minOf(it / 16, far) } },
                    exitTransition = { if (still) ExitTransition.None else fadeOut(tween(90)) + slideOutHorizontally(tween(115)) { -minOf(it / 26, far) } },
                    popEnterTransition = { if (still) EnterTransition.None else fadeIn(tween(115)) + slideInHorizontally(tween(140)) { -minOf(it / 26, far) } },
                    popExitTransition = { if (still) ExitTransition.None else fadeOut(tween(85)) + slideOutHorizontally(tween(115)) { minOf(it / 16, far) } },
                )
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

/** Install all variants of a page together. Navigation still matches and decodes the
 * actual arguments, including the different depths of atlas, abc and chem routes. */
internal fun pageFamily(route: String) = route.substringBefore('/').substringBefore('?').substringBefore('#').lowercase()

private typealias PageContent = @Composable androidx.compose.animation.AnimatedContentScope.(NavBackStackEntry) -> Unit

/** Only the tabs need destinations on a fresh launch. Saved tab stacks can contain
 * secondary pages, so restore their patterns before NavHost restores its entries. */
private class SecondaryPages(
    private val nav: NavHostController,
    private val visited: ArrayList<String>,
) {
    val open: (String) -> Unit = { navigate(it) { launchSingleTop = true } }
    private val back: () -> Unit = { nav.popBackStack() }
    private val resumeStudy: () -> Unit = { if (!nav.popBackStack("study", false)) open("study") }
    private val NavBackStackEntry.itemId get() = arguments?.getString("id").orEmpty()
    private val NavBackStackEntry.numberId get() = itemId.toLongOrNull() ?: 0L

    private val catalog by lazy(LazyThreadSafetyMode.NONE) { catalog() }
    private val families by lazy(LazyThreadSafetyMode.NONE) { catalog.keys.groupBy(::pageFamily) }
    private fun destination(pattern: String) = ComposeNavigatorDestinationBuilder(
        nav.navigatorProvider.getNavigator(ComposeNavigator::class.java), pattern, catalog.getValue(pattern)
    )

    fun restore(builder: NavGraphBuilder) {
        for (pattern in visited) if (pattern in catalog) builder.destination(destination(pattern))
    }

    fun navigate(route: String, options: NavOptionsBuilder.() -> Unit = {}) {
        for (pattern in families[pageFamily(route)].orEmpty()) {
            if (pattern !in visited) {
                nav.graph.addDestination(destination(pattern).build())
                visited.add(pattern)
            }
        }
        nav.navigate(route, options)
    }

    private fun catalog(): Map<String, PageContent> = buildMap {
        fun page(pattern: String, content: PageContent) { put(pattern, content) }
        page("hall") { HallScreen("", onBack = back, onOpen = open) }
        page("hall/{id}") { e -> HallScreen(e.itemId, onBack = back, onOpen = open) }
        page("confidence/{id}") { e -> ConfidenceScreen(e.itemId, onBack = back) }
        page("sleep") { SleepScreen(onBack = back) }
        page("parking") { ParkingScreen(onBack = back, onOpen = open) }
        page("letter") { LetterScreen(onBack = back) }
        page("pictures") { PicturesScreen("", onBack = back, onOpen = open) }
        page("picturesfor/{exam}") { e -> PicturesScreen(e.arguments?.getString("exam") ?: "", onBack = back, onOpen = open) }
        page("picture/{id}") { e -> PictureEditScreen(e.numberId, onBack = back, onOpen = open) }
        page("picturequiz/{id}") { e -> PictureQuizScreen(e.numberId, onBack = back) }
        page("duels") { DuelsScreen(onBack = back, onOpen = open) }
        page("duelnew/{friend}") { e -> DuelNewScreen(e.arguments?.getString("friend") ?: "", onBack = back) }
        page("duel/{id}") { e -> DuelScreen(e.numberId, onBack = back) }
        page("sprint") { SprintScreen(onBack = back) }
        page("crossword") { CrosswordScreen(onBack = back) }
        page("mindmaps") { MindMapsScreen(onBack = back, onOpen = open) }
        page("mindmap/{id}") { e -> MindMapScreen(e.numberId, onBack = back) }
        page("fastread") { FastReadScreen(onBack = back) }
        page("maths") { MathsScreen(onBack = back) }
        page("essays") { EssaysScreen(onBack = back) { navigate("essay/$it") { launchSingleTop = true } } }
        page("essay/{id}") { e -> (e.numberId).let { id -> EssayScreen(id, onBack = back) { navigate("essaywrite/$id") { launchSingleTop = true } } } }
        page("essaywrite/{id}") { e -> EssayWriteScreen(e.numberId, onBack = back) }
        page("speak") { SpeakScreen(onBack = back) }
        page("dayuse") { DayUseScreen(onBack = back) }
        page("tags") { TagsScreen(onBack = back) }
        page("yours/{page}") { e -> YoursScreen(e.arguments?.getString("page").orEmpty(), onBack = back) }
        page("pc") { PcScreen(onBack = back) }
        page("calmhome") { CalmHomeScreen(onBack = back) }
        page("studyfilm") { StudyFilmScreen(onBack = back, onStudy = resumeStudy) }
        page("inbox") { InboxScreen(onBack = back) }
        page("markwork") { MarkWorkScreen(onBack = back, onOpen = open) }
        page("timetablephoto") { TimetablePhotoScreen(onBack = back) }
        page("anki") { AnkiScreen(onBack = back, onOpen = { if (it == "review") nav.leaveToReview() else navigate(it) { launchSingleTop = true } }) }
        page("calendarplan") { CalendarPlanScreen(onBack = back, onOpen = open) }
        page("livetimer") { LiveTimerScreen(onBack = back) }
        page("places") { PlacesScreen(onBack = back) }
        page("health") { HealthScreen(onBack = back) { navigate(it) { launchSingleTop = true } } }
        page("graph") { GraphScreen(onBack = back) }
        page("qr") { QrScreen(onBack = back, onOpen = { r -> if (r == "review") nav.leaveToReview() else navigate(r) { launchSingleTop = true } }) }
        page("photoday") { PhotoDayScreen(onBack = back) }
        page("recorder") { RecorderScreen(onBack = back, onOpen = open) }
        page("recording/{id}") { e -> RecordingScreen(e.numberId, onBack = back) }
        page("deskclock") { DeskClockScreen(onBack = back) }
        page("nightsky") { NightSkyScreen(onBack = back) }
        page("music") { MusicScreen(onBack = back) }
        page("match") { MatchScreen(onBack = back) }
        page("palaces") { PalacesScreen(onBack = back, onOpen = open) }
        page("palace/{id}") { e -> PalaceScreen(e.numberId, onBack = back) }
        page("mnemonic") { MnemonicScreen(onBack = back) }
        page("results") { ResultsScreen(onBack = back) }
        page("report") { ReportScreen(onBack = back) }
        page("grow") { GrowScreen(onBack = back, onOpen = open) }
        page("coach") { CoachScreen(onBack = back, onSettings = { navigate("settings") }) }
        page("calm") { CalmScreen(onBack = back) }
        page("pro") { ProScreen(onBack = back) }
        page("settings") { SettingsScreen(onBack = back, onLetter = { navigate("letter") { launchSingleTop = true } }) }
        page("settings/{sec}") { e -> SettingsScreen(onBack = back, start = e.arguments?.getString("sec"), onLetter = { navigate("letter") { launchSingleTop = true } }) }
        page("study") { StudyScreen(onBack = back, onSettings = { navigate("settings/STUDY") }, onOpen = { r -> if (TABS.any { it.route == r }) nav.goTab(r) else navigate(r) { launchSingleTop = true } }) }
        page("garden") { GardenScreen(onBack = back, onStudy = resumeStudy) }
        page("jar") { JarScreen(onBack = back, onStudy = resumeStudy) }
        page("wallpaper") { WallpaperScreen(onBack = back, onExam = { navigate("exam") { launchSingleTop = true } }) }
        page("facedown") { FaceDownScreen(onBack = back) }
        page("ritual") { RitualScreen(onBack = back, onStudy = resumeStudy) }
        page("moves") { BreakMovesScreen(onBack = back) }
        page("plan") { PlanScreen(onBack = back) }
        page("exam") { NewExamScreen(onBack = back, onDone = { id -> navigate("exam/$id") { popUpTo("exam") { inclusive = true } } }) }
        page("exam/{id}") { e -> ExamScreen(e.itemId, onBack = back, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) navigate(r) { launchSingleTop = true } }) }
        page("photo") { PhotoScreen(null, onBack = back) }
        page("photo/{exam}") { e -> PhotoScreen(e.arguments?.getString("exam"), onBack = back) }
        page("test") { TestScreen("", onBack = back) { nav.leaveToReview() } }
        page("test/{exam}") { e -> TestScreen(e.arguments?.getString("exam") ?: "", onBack = back) { nav.leaveToReview() } }
        page("listen") { ListenScreen(onBack = back) }
        page("timetable") { TimetableScreen(onBack = back, onStudy = { navigate("study") { launchSingleTop = true } }, onOpen = open) }
        page("homework") { HomeworkScreen(onBack = back, onStudy = { navigate("study") { launchSingleTop = true } }) }
        page("blurt/{id}") { e -> BlurtScreen(e.itemId, onBack = back) }
        page("week") { WeekScreen(onBack = back, onShare = { navigate("timeline") { launchSingleTop = true } }) }
        page("timeline") { TimelineScreen(onBack = back) }
        page("kit/{id}") { e -> KitScreen(e.itemId, onBack = back) }
        page("morning/{id}") { e -> MorningScreen(e.itemId, onBack = back, onOpen = open) }
        page("reread/{id}") { e -> RereadScreen(e.itemId, onBack = back) }
        page("grades/{id}") { e -> GradesScreen(e.itemId, onBack = back) }
        page("bosses") { BossesScreen(onBack = back, onOpen = open) }
        page("boss/{id}") { e -> BossScreen(e.itemId, onBack = back, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) navigate(r) { launchSingleTop = true } }) }
        page("ready/{id}") { e -> ReadyScreen(e.itemId, onBack = back, onOpen = open) }
        page("cheatsheet/{id}") { e -> CheatSheetScreen(e.itemId, onBack = back) }
        page("paper/{id}") { e -> PaperScreen(e.itemId, onBack = back, onOpen = open) }
        page("mistakes/{id}") { e -> MistakesScreen(e.itemId, onBack = back, onOpen = open) }
        page("lights/{id}") { e -> LightsScreen(e.itemId, onBack = back, onOpen = { r -> if (r != "study" || !nav.popBackStack("study", false)) navigate(r) { launchSingleTop = true } }) }
        page("ask") { AskScreen("", onBack = back) }
        page("ask/{id}") { e -> AskScreen(e.itemId, onBack = back) }
        page("cram/{id}") { e -> CramScreen(e.itemId, onBack = back) }
        page("warmup/{id}") { e -> WarmupScreen(e.itemId, onBack = back, onOpen = { navigate(it) }) }
        page("hard") { HardScreen(onBack = back) }
        page("saved-search/{id}") { e ->
            val id=e.itemId
            FindScreen(onBack={nav.popBackStack()},onOpen={navigate(it)},initial=com.lockedin.morning.learn.Workflows.local.getString("search."+id,"").orEmpty())
        }
        page("find") { FindScreen(onBack = back, onOpen = { r -> if (TABS.any { it.route == r }) nav.goTab(r) else navigate(r) { launchSingleTop = true } }) }
        page("card/{id}") { e -> CardsScreen(onBack = back, onOpen = { navigate(it) }, start = e.numberId) }
        page("cards") { CardsScreen(onBack = back, onOpen = { navigate(it) }) }
        page("newcard") { NewCardScreen(onBack = back) }
        page("waitbuy") { WaitBuyScreen(onBack = back) }
        page("touch") { TouchScreen(onBack = back) }
        page("bag") { BagScreen(onBack = back) }
        page("winddown") { WindDownScreen(onBack = back, onOpen = open) }
        page("sleepsound") { SleepSoundScreen(onBack = back) }
        page("head") { HeadScreen(onBack = back, onOpen = open) }
        page("good") { GoodScreen(onBack = back) }
        page("routine") { RoutineScreen(onBack = back, onOpen = open) }
        page("move") { MoveScreen(onBack = back, onOpen = open) }
        page("water") { WaterScreen(onBack = back) }
        page("interval") { IntervalScreen(onBack = back) }
        page("outside") { OutsideScreen(onBack = back) }
        page("sitting") { SittingScreen(onBack = back) }
        page("meals") { MealsScreen(onBack = back, onOpen = open) }
        page("mymeals") { MyMealsScreen(onBack = back) }
        page("shopping") { ShoppingScreen(onBack = back, onOpen = open) }
        page("household") { HouseholdScreen(onBack = back) }
        page("cooktimers") { CookTimersScreen(onBack = back) }
        page("chores") { ChoresScreen(onBack = back, onOpen = open) }
        page("books") { BooksScreen(onBack = back, onOpen = open) }
        page("book/{id}") { e -> BookScreen(e.numberId, onBack = back) }
        page("challenges") { ChallengesScreen(onBack = back) }
        page("life") { LifeHubScreen(onBack = back, onOpen = open) }
        page("money") { MoneyScreen(0, onBack = back) }
        page("savings") { MoneyScreen(1, onBack = back) }
        page("bills") { MoneyScreen(2, onBack = back) }
        page("add") { QuickAddScreen(onBack = back, onOpen = open) }
        page("order") { InOrderScreen(onBack = back) }
        page("compare") { CompareScreen(onBack = back) }
        page("filltable") { FillTableScreen(onBack = back) }
        page("drawit") { DrawItScreen(onBack = back) }
        page("verbs") { VerbsScreen(onBack = back) }
        page("capsule") { CapsuleScreen(onBack = back) }
        page("guesstime") { GuessTimeScreen(onBack = back) }
        page("studybingo") { StudyBingoScreen(onBack = back) }
        page("atlas") { AtlasScreen(onBack = back, onOpen = open) }
        page("atlas/{id}") { e -> RegionScreen(e.itemId, onBack = back, onOpen = open) }
        page("atlas/{id}/{way}") { e -> RoundScreen(e.itemId, e.arguments?.getString("way") ?: "", onBack = back) }
        page("actions") { ActionsScreen(null) { nav.popBackStack() } }
        page("actions/{id}") { e ->
            ActionsScreen(e.arguments?.getString("id")) { nav.popBackStack() }
        }
        page("desk/{page}") { e ->
            Desk(e.arguments?.getString("page") ?: "home", back) { navigate(it) }
        }
        page("studio-videos") { StudioScreen(null, back, videos = true) { navigate(it) } }
        page("studio") { StudioScreen(null, back) { navigate(it) { launchSingleTop = true } } }
        page("studio/{id}") { e ->
            StudioScreen(e.arguments?.getString("id"), back) { to ->
                navigate(to) { popUpTo("studio/{id}") { inclusive = true } }
            }
        }
        page("discover/{tool}") { e ->
            DiscoveryScreen(e.arguments?.getString("tool").orEmpty(), back) {
                navigate(it)
            }
        }
        page("podcast") { CastScreen(onBack = back, onOpen = open) }
        page("podcast/{id}") { e -> CastPlayerScreen(e.numberId, onBack = back) }
        page("stories") { StoriesScreen(onBack = back) }
        page("brief") { BriefScreen(false, onBack = back, onOpen = open) }
        page("brief/now") { BriefScreen(true, onBack = back, onOpen = open) }
        page("melody") { MelodyScreen(onBack = back) }
        page("numbers") { NumbersScreen(onBack = back, onOpen = open) }
        page("numbers/{tag}/{kind}") { e -> NumbersRoundScreen(e.arguments?.getString("tag") ?: "es-ES", e.arguments?.getString("kind") ?: "", onBack = back) }
        page("talk") { TalkScreen(onBack = back, onOpen = open) }
        page("talk/{id}") { e -> TalkRunScreen(e.itemId, onBack = back) }
        page("dictation") { DictationScreen(onBack = back, onOpen = open) }
        page("dictation/{id}") { e -> DictationRoundScreen(e.itemId, onBack = back) }
        page("abc") { AbcScreen(onBack = back, onOpen = open) }
        page("abc/{id}") { e -> AbcSetScreen(e.itemId, onBack = back, onOpen = open) }
        page("abc/{id}/{what}") { e -> AbcLessonScreen(e.itemId, e.arguments?.getString("what") ?: "next", onBack = back) }
        page("readmusic") { ReadMusicScreen(onBack = back, onOpen = open) }
        page("readmusic/{id}") { e -> MusicRoundScreen(e.itemId, onBack = back) }
        page("code") { CodeScreen(onBack = back, onOpen = open) }
        page("code/{id}") { e -> CodeTopicScreen(e.itemId, onBack = back, onOpen = { navigate(it) { popUpTo("code") } }) }
        page("owncode") { OwnCodeScreen(onBack = back) }
        page("chem") { ChemScreen(onBack = back, onOpen = open) }
        page("chem/e/{id}") { e -> EquationScreen(e.itemId, onBack = back, onOpen = { navigate(it) { popUpTo("chem") } }) }
        page("chem/m/{id}") { e -> MoleculeScreen(e.itemId, onBack = back, onOpen = { navigate(it) { popUpTo("chem") } }) }
        page("lab") { LabScreen(onBack = back, onOpen = open) }
        page("lab/{id}") { e -> ExperimentScreen(e.itemId, onBack = back, onOpen = { navigate(it) { popUpTo("lab"); launchSingleTop = true } }) }
        page("explainers") { ExplainersScreen(onBack = back, onOpen = open) }
        page("explainer/{id}") { e -> ExplainerScreen(e.itemId, onBack = back, onOpen = { r -> navigate(r) { popUpTo("explainer/{id}") { inclusive = true } } }) }
        page("videos") { com.lockedin.morning.ui.video.VideosScreen(onBack = back) }
        // A video from a search result: it plays, and the page before it stays open.
        page("play/{id}") { e ->
            val context = androidx.compose.ui.platform.LocalContext.current
            LaunchedEffect(Unit) {
                com.lockedin.morning.ui.video.VideoActivity.open(context, listOf(e.itemId))
                nav.popBackStack()
            }
        }
        page("toolbox") { ToolboxScreen(onBack = back, onOpen = open) }
        page("tool/{id}") { e -> ToolScreen(e.itemId, onBack = back) }
        page("trips") { TripsScreen(onBack = back) }
        page("dates") { DatesScreen(onBack = back) }
        page("upkeep") { UpkeepScreen(onBack = back) }
        page("care") { CareScreen(onBack = back) }
        page("hobbies") { HobbiesScreen(onBack = back) }
        page("tidy") { TidyScreen(onBack = back) }
        page("hours") { HoursScreen(onBack = back) }
        page("explain") { ExplainScreen("", onBack = back) { nav.leaveToReview() } }
        page("explain/{id}") { e -> ExplainScreen(e.itemId, onBack = back) { nav.leaveToReview() } }
        page("teach") { TeachScreen("", onBack = back) { nav.leaveToReview() } }
        page("teach/{id}") { e -> TeachScreen(e.itemId, onBack = back) { nav.leaveToReview() } }
        page("year") { YearScreen(onBack = back) }
        page("texts") { TextsScreen(onBack = back, onOpen = open) }
        page("newtext") { NewTextScreen(onBack = back, onDone = { id -> navigate("text/$id") { popUpTo("newtext") { inclusive = true } } }) }
        page("text/{id}") { e -> TextScreen(e.itemId, onBack = back) }
        page("recall/{t}") { e -> RecallScreen(e.arguments?.getString("t")?.toLongOrNull() ?: 0L, onBack = back) }
        page("video/{id}") { e -> VideoScreen(e.itemId, onBack = back, onOpen = open, onQuiz = { navigate("quiz/${e.arguments?.getString("id")}") }) }
        page("quiz/{id}") { e -> QuizScreen(e.itemId, onBack = back) }
        page("note") { NoteScreen(onBack = back, onDone = { id -> navigate("video/$id") { popUpTo("note") { inclusive = true } } }) }
    }
}
