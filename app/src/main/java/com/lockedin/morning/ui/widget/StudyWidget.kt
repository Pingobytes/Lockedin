package com.lockedin.morning.ui.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import com.lockedin.morning.R

/** Today's study minutes and the next subject. One tap on Start begins the session. */
class StudyWidgetReceiver : HomeWidget(listOf(SizeF(110f, 48f), SizeF(230f, 48f), SizeF(230f, 100f))) {
    override suspend fun load() { Widget.load() }

    override fun draw(ctx: Context, size: SizeF) = RemoteViews(ctx.packageName, R.layout.w_study).apply {
        val d = Widget.state.value
        val wide = size.width >= 230f
        val tall = size.height >= 100f
        val done = d.studyGoal in 1..d.studyMin
        box(d.clear)
        setOnClickPendingIntent(android.R.id.background, open(ctx, "study"))
        setTextViewText(R.id.w_min, if (d.studyGoal > 0) "${d.studyMin} of ${d.studyGoal} min" else "${d.studyMin} min today")
        setTextViewTextSize(R.id.w_min, TypedValue.COMPLEX_UNIT_SP, if (wide) 16f else 13f)
        tint(ctx, R.id.w_min, if (done) R.color.w_mint else R.color.w_fg)
        show(R.id.w_subject, wide)
        setTextViewText(R.id.w_subject, d.studySubject)
        setTextViewText(R.id.w_start, if (d.studyOn) "Open" else "Start")
        setOnClickPendingIntent(R.id.w_start, open(ctx, "@study"))
        val part = (d.studyMin * 1000 / d.studyGoal.coerceAtLeast(1)).coerceAtMost(1000)
        listOf(R.id.w_bar to !done, R.id.w_bar_done to done).forEach { (id, on) ->
            show(id, tall && d.studyGoal > 0 && on)
            setProgressBar(id, 1000, part, false)
        }
        show(R.id.w_exam, tall && d.exam.isNotEmpty())
        setTextViewText(R.id.w_exam, d.exam)
    }
}
