package com.lockedin.morning.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.lockedin.morning.App
import com.lockedin.morning.R
import com.lockedin.morning.core.Time
import com.lockedin.morning.guard.Study
import com.lockedin.morning.learn.Exams
import com.lockedin.morning.learn.Paths
import com.lockedin.morning.learn.Progress
import com.lockedin.morning.ui.main.MainActivity
import com.lockedin.morning.ui.main.chosenSubject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** What the widget shows. */
data class WidgetData(
    val streak: Int = 0,
    val xp: Int = 0,
    val goal: Int = 50,
    val lessonDone: Boolean = false,
    /** Left the lesson today without a pass. */
    val lessonSkipped: Boolean = false,
    val bankMin: Int = 0,
    val bankOn: Boolean = true,
    val next: String = "",
    /** Last 7 days, oldest first: true on a good day. */
    val week: List<Boolean> = emptyList(),
    /** Pro see-through style. */
    val clear: Boolean = false,
    val studyMin: Int = 0,
    /** Minutes of the daily plan, or 0. */
    val studyGoal: Int = 0,
    val studySubject: String = "",
    val studyOn: Boolean = false,
    /** "Biology in 12 days". */
    val exam: String = "",
)

object Widget {
    val state = MutableStateFlow(WidgetData())
    private var job: Job? = null

    suspend fun load(): WidgetData {
        val s = App.settings
        val d = App.db.days().get(Time.today())
        val st = try { Progress.streak().days } catch (_: Exception) { 0 }
        val good = App.db.days().sinceNow(Time.format(Time.todayDate().minusDays(6)))
            .filter { Progress.isGood(it) }.map { it.day }.toSet()
        val week = (6 downTo 0).map { Time.format(Time.todayDate().minusDays(it.toLong())) in good }
        return WidgetData(
            streak = st, xp = d?.xp ?: 0, goal = s.dailyXpGoal,
            lessonDone = (d?.lessons ?: 0) > 0,
            lessonSkipped = (d?.lessons ?: 0) == 0 && App.lock.completedDay == Time.today(),
            bankMin = Progress.bankLeft(d) / 60, bankOn = s.bankEnabled,
            next = Paths.currentUnit()?.title ?: "",
            week = week,
            clear = s.widgetStyle == "clear" && com.lockedin.morning.core.Pro.active,
            studyMin = Study.todaySec() / 60, studyGoal = if (s.studyDaily) s.studyMin else 0,
            studySubject = Study.label(chosenSubject()), studyOn = App.lock.studyOn,
            exam = Exams.coming().firstOrNull()?.let { "${it.title} ${Exams.inDays(it.daysLeft(Time.todayDate()))}" } ?: com.lockedin.morning.learn.world.Prizes.shelf.load().let { b -> b.prizes.find { it.id == b.widget }?.let { p -> "★ " + p.own.ifEmpty { p.title } } }.orEmpty(),
        ).also { state.value = it }
    }

    /** Reload and redraw, a moment after the last change (many changes come in a row). */
    fun refreshSoon() {
        job?.cancel()
        job = App.scope.launch {
            delay(2000)
            try { load(); LockedInWidgetReceiver().redraw(App.ctx); StudyWidgetReceiver().redraw(App.ctx); SkyWidgetReceiver().redraw(App.ctx) } catch (_: Exception) {}
        }
    }
}

/** A home-screen widget in Android's own views. Each size in [sizes] has its own picture, and Android shows the one that fits. */
abstract class HomeWidget(private val sizes: List<SizeF>) : AppWidgetProvider() {
    /** Reads what the widget shows. */
    protected abstract suspend fun load()
    protected abstract fun draw(ctx: Context, size: SizeF): RemoteViews

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = soon(ctx, ids)
    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, o: Bundle) = soon(ctx, intArrayOf(id))

    private fun soon(ctx: Context, ids: IntArray) {
        val wait = goAsync()
        App.scope.launch {
            try { load(); show(ctx, ids) } catch (e: Exception) { android.util.Log.w("LockedIn", "widget", e) } finally { wait.finish() }
        }
    }

    /** Draws each widget of this kind again. */
    suspend fun redraw(ctx: Context) {
        if (com.lockedin.morning.core.Practice.on) return
        val ids = AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, javaClass))
        if (ids.isNotEmpty()) { load(); show(ctx, ids) }
    }

    /** For the mini videos: the widget as it is now, in one size. */
    internal suspend fun show(ctx: Context, size: SizeF): RemoteViews { load(); return draw(ctx, size) }

    private fun show(ctx: Context, ids: IntArray) {
        val mgr = AppWidgetManager.getInstance(ctx)
        if (Build.VERSION.SDK_INT >= 31) { mgr.updateAppWidget(ids, RemoteViews(sizes.associateWith { draw(ctx, it) })); return }
        ids.forEach { id ->
            val o = mgr.getAppWidgetOptions(id)
            fun fit(w: String, h: String) = draw(ctx, fit(sizes, o.getInt(w).toFloat(), o.getInt(h).toFloat()))
            mgr.updateAppWidget(id, RemoteViews(
                fit(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
                fit(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)))
        }
    }

    companion object {
        /** The biggest size that fits in [w] x [h] dp, or the smallest one. */
        fun fit(sizes: List<SizeF>, w: Float, h: Float): SizeF =
            sizes.filter { it.width <= w && it.height <= h }.maxByOrNull { it.width * it.height } ?: sizes.minBy { it.width * it.height }

        /** Opens the app, on [route] if there is one. Each route needs its own action, or Android gives all buttons the same intent. */
        fun open(ctx: Context, route: String?): PendingIntent = PendingIntent.getActivity(ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).setAction("open.${route ?: "app"}")
                .apply { if (route != null) putExtra(MainActivity.EXTRA_OPEN, route) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

internal fun RemoteViews.show(id: Int, on: Boolean) = setViewVisibility(id, if (on) View.VISIBLE else View.GONE)
/** A text colour that follows light and dark mode. */
internal fun RemoteViews.tint(ctx: Context, id: Int, color: Int) {
    if (Build.VERSION.SDK_INT >= 31) setColor(id, "setTextColor", color) else setTextColor(id, ctx.getColor(color))
}
internal fun RemoteViews.box(clear: Boolean) = setInt(android.R.id.background, "setBackgroundResource", if (clear) R.drawable.w_box_clear else R.drawable.w_box)

/** Streak, XP, lesson and bank. */
class LockedInWidgetReceiver : HomeWidget(listOf(SizeF(110f, 48f), SizeF(250f, 110f), SizeF(250f, 130f))) {
    override suspend fun load() { Widget.load() }

    override fun draw(ctx: Context, size: SizeF) = RemoteViews(ctx.packageName, R.layout.w_streak).apply {
        val d = Widget.state.value
        val wide = size.width >= 200f && size.height >= 100f
        box(d.clear)
        setOnClickPendingIntent(android.R.id.background, open(ctx, null))
        setTextViewText(R.id.w_streak, "${d.streak}")
        setTextViewText(R.id.w_xp, "${d.xp} of ${d.goal}")
        show(R.id.w_check, !wide && d.lessonDone)
        show(R.id.w_week, wide && d.week.isNotEmpty())
        show(R.id.w_more, wide)
        if (!wide) return@apply
        intArrayOf(R.id.w_d0, R.id.w_d1, R.id.w_d2, R.id.w_d3, R.id.w_d4, R.id.w_d5, R.id.w_d6).forEachIndexed { i, id ->
            tint(ctx, id, if (d.week.getOrElse(i) { false }) R.color.w_light else if (i == 6) R.color.w_muted else R.color.w_track)
        }
        setProgressBar(R.id.w_bar, 1000, d.xp * 1000 / d.goal.coerceAtLeast(1), false)
        setTextViewText(R.id.w_lesson, if (d.lessonDone) "Done" else if (d.lessonSkipped) "Skipped" else "Waiting")
        tint(ctx, R.id.w_lesson, if (d.lessonDone) R.color.w_mint else R.color.w_fg)
        show(R.id.w_bankbox, d.bankOn)
        setTextViewText(R.id.w_bank, "${d.bankMin} min")
        // Two rows of icons have no space for this line on some phones.
        show(R.id.w_next, d.next.isNotEmpty() && size.height >= 125f)
        setTextViewText(R.id.w_next, "Next: ${d.next}")
    }
}
