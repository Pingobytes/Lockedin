# Locked In

Locked In turns your phone into a teacher. Each morning, your first unlock opens a short lesson: a YouTube video from channels you chose, then a quiz. What you learn becomes flashcards that come back just before you would forget them. Distracting apps get a breathing pause, and you pay for them with minutes you earn by learning.

Try [Emergency exit](#emergency-exit) before enabling restrictions. The study tools also work with restrictions off.

## Find your way

The full **Today** view puts your next activity and XP goal above four shortcuts. **Study desk** opens your tools, **Timer** opens a study session, **Shorts** opens the video blockers, and **Find** searches across the app. In the compact view, tap **Full Today** to restore the shortcuts.

In **Today → Shorts**, check **Current status** below your saved preferences. A saved switch can be on while blocking is inactive. Tap the status banner to review restrictions, check permissions or inspect a pause. Enabling saved rules can also activate scheduled locks and gates. Review them first.

## Actions

Open **Today → Explore → Actions**, **Learn → Studio → Actions**, or use global search. The 500 actions are grouped into 25 sections. Bookmark any action for quick access under **Saved**.

- **Your history** has 100 read-only actions for your queue, cards, reviews, study sessions and attention records. The screens show the relevant history window. If a section has no records, it says so.
- **Writing**, **Planning**, **Analysis** and **Making** have 400 actions that operate on input you supply. Use **Try example** to see the input format or **From notes** to import a saved lesson note.
- Run an action, select or copy the result, or save it to a file. **Next action** passes a result to another editor. **Replace input** applies a result in the current editor. Check that the next action accepts the same format.

Editor input is limited to 12,000 characters and 300 nonempty lines. Some algorithms have tighter limits on data size. Large results are shortened and marked, and exporting a shortened result is disabled. History calculations use recorded events. Text checks are heuristics, including those for writing style and source code. Dates and times use the device time zone.

## Studio

Open **Today → Studio** or **Learn → Studio**. Search the 500 offline activities by topic and save favourites. Use **Unfinished** to find activities you haven't completed.

- The 100 calculators show the working and result for editable examples.
- The 100 silent timers split a 1–60 minute session into preparation, work and finish. A timer keeps its start time when you leave. Open it again to see the remaining time or record completion.
- The 100 checklists remember each tick. The 100 writing templates have three prompts and a **Save draft** button.
- The 100 short quizzes include explanations and retries.

Use **Watch walkthrough** in an activity or tap the play icon above filtered results to watch them in order. **Learn → Studio → Studio videos** starts the full collection. Autoplay starts off. Tap the speed label to cycle through 0.5×, 1×, 1.5× and 2×. These captioned videos use Kotlin Canvas drawing at playback time. They require no downloads, audio or media files. **Reduce motion** in appearance settings steps through still frames.

The five text packs in `app/src/main/assets/studio` supply both the interactive activities and their video sequences. Activity keys use the pack and title, so keep titles stable when editing a pack. Run `StudioTest` after editing.

## Install

1. On your Android phone, open the [latest release](../../releases/latest).
2. Download `LockedIn.apk` and open it. If Android asks, allow installs from your browser.
3. Open Locked In and follow the 8 setup steps.
4. Turn on the accessibility service when the app asks. Without it, the lesson lock, the gate and focus mode do not work.

Updates: open **Settings → Updates → Check for updates** in the app.

### Local preview

Run `./gradlew -PsideBySide=true :app:assembleDev :app:testDevUnitTest` to build **Locked In Preview**. Its Android package is `com.lockedin.morning.preview`. It has its own storage, preferences and permissions. You can skip accessibility in the preview to try the study activities alongside your existing installation. Keep lock controls enabled in only one copy. The preview is a local development build and receives no release updates.

### Study desk

Open **Today → Study desk**. Browse seven categories or search using words from a title and description, such as “exam photos”. Tap the bookmark beside a tool to add it to **Pinned**. Start with **Emergency access** to check local playback without starting a lesson.

- **Habit experiment** lets you build one routine in short efforts. Choose **Plan → Routine, wake time and maintenance** for a different step order on limited-equipment days, a cue relative to waking or a later maintenance check. In **Today**, save each effort and pick one daily result. **Record** shows four weeks of progress and patterns you report in daily details. In **Grow → Habits**, you can also give two habits a shared cue when you often check them off on the same days.
- **Work session** lets you set a timer or work until you deliver a result. Write what “done” means, then record steps, pause or finish whenever you like. A timed session can prompt you halfway through if you have no steps yet and remind you to save in the last minute. You can send a thought to a project for later. Open the session reviews to compare your planned goal, actual output and focus ratings. These sessions leave your phone unlocked and award no XP. A five-minute extension checks availability on an already connected phone calendar.
- **App passes → Gates** lets you preview your own opening question and reminder for each distracting app or site. At a gate, choose **My task** for a short visit or save the task for later. Use **Now** to finish early or enable a quiet countdown. Live gates and countdowns need the accessibility service. You can plan and preview with the service off.
- **App passes → Plan** lets you share a single catch-up timer across apps or allow one live event. Pick a start and end on the same day. **Sign in** allows one app through focus for two minutes. **Trip** lasts until you choose **End trip**. Daily limits and lesson, study, morning and night restrictions still apply. **Project** groups visits under a label in the optional report without changing access.
- **App passes → Experiment** compares your usual gate with an extra question about when to leave. Choose the share of decisions to leave or the average minutes requested. Starting tomorrow, the two prompts alternate for 14 days. Results need three complete weekday pairs. Mark an unusual day under **Days** to exclude it. After the comparison you can try the question for seven more days. It switches off on the review date unless you choose to keep it.
- **App passes → Report** lets you estimate yesterday’s discretionary time before looking at the recorded visits. Tap a visit to label it. **Week** shows the average for the previous seven full days once three are eligible. A day without a recorded pass stays unknown until you confirm zero. You can exclude an event and undo the exclusion. These figures cover recorded passes only, grouped by their local start date.
- **Motion lab → Ball drop** lets you sketch a trajectory, stop a cart halfway through a fall and replay the other choice. **Find error** includes one deliberate jump for you to locate. The model ignores drag and rounds gravity to 10 m/s².
- **Motion lab → Scenes** lets you drag shapes at the start and end, add a question at a frame and play the result backwards. Try **Inspect** for magnification, **Recall** to rebuild the diagram or **Storyboard** to watch and reconstruct the rain cycle. All of these animations are drawn in code.
- **Morning fit → Tomorrow** lets you choose an offline video or put a task ahead of your lesson. **Roster** previews a repeating pattern of up to 56 days. A and B are named household or shift routines. A dash skips the lesson lock for that day. Other restrictions are separate.
- **Morning fit → Exceptions** uses an already connected calendar. A saved time interval stays fixed if the original appointment moves.
- **Term plan → Calendar** can preview one-off calendar entries and reserve a reading block before an assessment. Check travel time and partner availability before saving.
- **Projects** stores milestones, trials, materials, equipment bookings and evidence on this device. Press **Save handover** before switching projects. **Portfolio** previews the exact text you can export. A project timer runs until stopped.
- **Learn → Queue** lets you move an unfinished lesson to another date. It returns to Today without scheduling a lock.

[Implementation report](docs/implementation.csv) lists individual proposals, current scope and related sources. Regenerate it with `python3 tools/idea_coverage.py`. The script checks IDs and file references. Status is a manual assessment of scope, separate from the automated tests.

## Study now and Explore

On Today, tap **Study now** for a short practice round. Cards for exams in the next week come first, followed by due cards and frequent misses. Adjust the estimated time from 1 to 15 minutes. Extra practice leaves your spaced review dates alone. With no cards yet, the app offers an illustrated question.

Study now and the **Three-minute feed** save answers on this device for the day. Return from Today to resume unfinished practice. The feed returns to the first unanswered question, including any you skipped. After a round, **Retry missed** lets you practise mistakes while keeping the first score visible on the results page. Each activity awards XP once per day. Starting another card round gives priority to misses and cards you didn’t just recall.

**Explore** has a search box and six groups. After you use several activities, frequent choices appear first. Tap **All 30 activities** to expand the full list. Use **Adaptive library** to clear visits or turn this off.

| Group | What to try |
| --- | --- |
| Quick starts | Study now, a five-question swipe feed, the daily mystery lesson, five interactive films with prediction stops and six practical missions |
| Your knowledge | Explore subject clusters and your library, clear skill challenges, revisit repeated mistakes, check curriculum coverage, search saved material or compare past recall |
| Conversation | Practise oral exams, explanations based on your interests, debates, everyday language and job interviews. Guided exercises work without AI. Configure AI under Settings → Daily lesson for tailored replies. |
| Listen | Play a personal radio mix, import text or a PDF for a narrated book, use spoken study commands or interrupt an existing study podcast with **Ask the hosts** |
| Adventures | Grow Pip, collect a weekly souvenir, earn seasonal colours and restart with three study days at your own pace |
| Phone and routine | Fit lessons before departure, check your purpose during an app pass, see your frequent gate hours, practise exits, learn about recovery and customise the adaptive library |

**Smart mornings** and **Why am I here?** are opt-in. Smart mornings uses the next class or a chosen departure time. When a normal lesson might overrun, it selects offline explainers and reserves 45 seconds for the quiz. Actual narration and quiz times vary. The lesson lock ends at the deadline even if the quiz is still running. You can keep studying or use Back to leave. After your departure time, new lessons stay unlocked for the rest of the day. A purpose check appears after three minutes of a timed gate pass. Continuing keeps the original deadline.

The curriculum check matches keywords in your cards. It estimates coverage from saved reviews. The distraction forecast ranks hours by timed gate openings over 28 days. Both are estimates. Audiobook and radio playback pause when their screen closes. Reopen the same document to resume a bookmarked chapter.

## The daily lesson

1. **When it starts.** Your first unlock in the time window (default 5:00–13:00) opens the lesson. If an alarm is due within 2 hours, it waits. Work or school hours can switch it off.
2. **The video.** The app picks a video from your genres that fits your length. Choose a preset or set your own minimum and maximum from 3 to 240 minutes per video. You can also queue your own videos: paste a link, or share a video from the YouTube app to Locked In.
3. **Watching.** Rewinding is fine. Skipping ahead does not count, and speed-ups do not count either. "To furthest" jumps back to where you were.
4. **The quiz.** Score 70% (you can change this) to pass. If you miss, the app shows what you missed and the time in the video, then you try again.
5. **Explain it back.** Optional. Write the main idea in your own words. With an AI key, the AI grades it and gives feedback.
6. **Done.** You get XP, screen-time minutes and a streak day. The quiz becomes flashcards.

**Breaks:** up to 15 minutes per lesson (5, 10 or 15 at a time). A timer shows in your notifications.

**Extra lessons:** after today's lesson, "Do another lesson" starts one that does not lock the phone.

## Pick up a lesson later

Open **Learn → Queue** for unfinished videos. In an unlocked lesson, tap **Save & exit** on the video or use Back during the video or quiz. A locked lesson still has **Hold to exit**. You can also return after a playback failure or a switch to offline lessons. Today offers your latest unfinished video. A resumed lesson stays unlocked and ends after that lesson.

Playback restarts a few seconds before your saved position. Rewinding preserves how far you actually watched. If the video was complete, you return to the start of its quiz. The app remembers positions for the 20 most recently interrupted lessons. Older unfinished videos can restart from the beginning.

Tap a queued video to **Watch now** without locking, **Play next** or **Move to end**. The queue shows the total known runtime and flags missing durations. Removing a queued video keeps its notes and any previous completion.

For a short offline session, choose **Build an offline mix**. Set a budget from 2 to 15 minutes and optionally select a subject. Preview the titles, estimated playback time and question count. Shuffle for another selection or start unlocked. The estimate allows 45 seconds for the quiz.

## Review (spaced repetition)

- Cards use **FSRS-6**, the modern scheduler that Anki also offers. Each card comes back when your chance of recall drops to your target (default 90%).
- Flashcards: flip, then rate Forgot / Hard / Good / Easy. Each button shows when the card comes back.
- Missed cards come back once more in the same session.
- New cards per day and target recall are in Settings.

## Mindful gate and screen-time bank

- Pick your distracting apps (Instagram, TikTok, X, Snapchat, Reddit and so on).
- When you open one, a breathing pause comes first. It grows a little each time you open the app that day. Studies of this kind of pause (the "one sec" study, PNAS 2023) show about 57% fewer opens.
- Then you choose: **Back out** (+2 XP), **review 5 cards** to earn time, or open the app for 5, 10 or 15 minutes.
- Time in those apps comes from your **screen-time bank**: 20 free minutes a day, +30 minutes per lesson, +1 minute per right review card.
- You can block Shorts in YouTube and YouTube Morphe, and Reels in Instagram. This is experimental, because the apps can change their screens.

## Focus mode

Start 25, 50 or 90 minutes of focus on the Today screen. Distracting apps are blocked until the timer ends. You get 1 XP per 5 minutes, plus 10 XP for finishing.

## Progress (the Duolingo part)

- **XP and levels** from lessons, reviews, focus and backing out of apps.
- **Daily goal**: Casual 20, Regular 50, Serious 100 or Intense 150 XP.
- **Streak** with **freezes**: you earn one freeze every 7 streak days (you can hold 2). A freeze covers a missed day.
- **3 daily quests** and a +20 XP chest when all three are done.
- **Personal league**: Bronze to Master. You compete with your own last 4 weeks, not with strangers.
- **Badges**, a 16-week heatmap and weekly charts on the You tab.

## AI (optional, free options)

The app works without AI: it builds fill-in-the-blank questions from the captions. An AI key gives a summary, key takeaways, real questions, flashcards and feedback on your explanation.

| Provider | Cost | Get a key |
|---|---|---|
| Gemini (recommended) | Free tier | aistudio.google.com/apikey |
| Groq | Free tier | console.groq.com/keys |
| OpenRouter | Free models | openrouter.ai/keys |
| Claude | Paid | console.anthropic.com |

- If a video has no captions, Gemini can watch the video itself.
- The app tries the providers in the order above. If one fails, it tries the next.
- Keys stay on your phone. Requests go straight from your phone to the provider.

On some phones (for example a new Galaxy or Pixel), Android has a small AI of its own. The app uses it when you have no key: Settings → Daily lesson → AI on this phone. The text stays on the phone.

## LockedIn on the PC (Linux with KDE Plasma 6)

When you study on the phone, the PC turns on Do Not Disturb, and the sites that you chose go away. A page in your browser shows the timer and the list of today. You can tick things off, start the timer and type cards with a real keyboard. Paste a list ("word - meaning" on each line) to make many cards at once.

```bash
curl -fsSL https://raw.githubusercontent.com/Pingobytes/Lockedin/main/pc/install.sh | bash
~/.local/bin/lockedin-pc pair
```

1. Type the code in the app: Life → LockedIn on the PC.
2. Open **LockedIn** in the start menu of the PC, or run `lockedin-pc open`.

The phone finds the PC over adb (cable or wireless debugging) or over the same Wi-Fi. If a firewall is on, `lockedin-pc status` shows the rule to add. Over adb, the PC can call the phone at once. Over Wi-Fi only, your cards wait on the PC until you open the app or study. `lockedin-pc off` opens the PC again, and `lockedin-pc uninstall` removes all of it. It needs no root.

Your day and your cards travel encrypted with a key from your code. The page answers only to the browser of this PC. The tests: `python3 pc/test_pc.py`.

## Genres and channels

- 11 genres: Business & sales, Educational, Study & productivity, Science & maths, Sports, Fitness & health, Money & investing, Tech & coding, History, Mindset, Languages.
- Go to **Learn → Genres → Daily lesson** to set a length and choose one to four videos. Turn on **Different weekend length** for a separate Saturday and Sunday range. The same editor appears in lesson settings. Automatic path and channel picks use those bounds. Queued videos and short offline mixes have their own timing.
- Search for a genre or channel. Tap a genre’s name to turn it on or off, or the channel list underneath to adjust individual channels. You can add your own at the bottom.
- **Prefer** moves a channel up the list of eligible videos. **Mute** removes that channel name from automatic genre and path picks. Open the preferred and muted count to change your choices, even for a genre that is off. Your queue stays available.
- Before an automatic video starts, choose **Pick another video** to skip the suggestion. For a queued video, choose **Keep in queue and pick another** to leave it in place for the next session. Other queued videos come before recommendations. A swap keeps the current lock and deadline. Flashcards are prepared when playback starts.
- The list lives in `app/src/main/assets/genres.json`. The app downloads the newest copy from this repo once a day, so you can change channels without a new APK.

## Emergency exit

You can rehearse the exit in setup, **Settings → Strict mode** or **Explore → Emergency exit practice**. Try Hold only, Type or Wait without changing your settings. The practice timer lasts three seconds. Practice never activates or releases a real lock.

The exit remains visible when video controls fade. After a few seconds of searching for a video, **Use offline lessons now** lets you switch without waiting for the network. If lesson loading, playback or quiz preparation stalls for 18 seconds, **Unlock now** ends the lesson without a grade. Playback failure also offers retry and a switch to offline explainers. A deliberate pause does not start the stall timer.

- **Three quick taps** on the exit button pause restrictions for one hour. Enable **Single tap exit** in **Emergency access** for a single press. The phone icon also opens the dialler.
- **Hold for two seconds** to see exit options. **Exit privately now** pauses for an hour, or 24 hours if selected. Private exits skip the exit history and partner alert. Other learners can still see when you leave a shared session.
- Choosing a reason saves the exit and can notify a linked partner. **Real emergency** bypasses strict typing or waiting.
- On supported launchers, long-press the app icon and choose **Pause restrictions** to confirm a 24-hour pause. An exit notification needs Android notification permission.
- Automatic release depends on the configured time limit and Android service availability. Check the gesture on your own device before relying on it. A developer preview uses its own permissions and cannot release a lock from another installation.

## Privacy

- Your data stays on your phone (Room database and preferences). It goes to a server only if you turn on a feature that needs one, for example Friends. [PRIVACY.md](PRIVACY.md) names each of them.
- The accessibility service checks which app is open. For the Shorts/Reels blocker, it also checks which screen of that app is open. It does not read your text or messages.
- Network requests go to YouTube (videos, captions, channel feeds), to GitHub (genre list and updates) and to the AI provider whose key you added.

## Build it yourself (Linux)

```bash
sudo apt install openjdk-21-jdk
# Android SDK: install Android Studio, or the command-line tools into ~/Android/Sdk
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew testDebugUnitTest assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Stack: Kotlin 2.1, Jetpack Compose (Material 3), Room. Minimum Android 8.0 (API 26), target API 35.

CI (`.github/workflows/build.yml`) builds a signed APK on every push to `main` and publishes it as the latest release. It then runs the app on an emulator and pushes screenshots of each screen to the `ui-screens` branch.

Version 3 is a full rewrite. It does not keep data from version 2, so setup runs again after the update.
