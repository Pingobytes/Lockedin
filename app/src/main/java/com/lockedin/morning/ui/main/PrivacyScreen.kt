package com.lockedin.morning.ui.main

import com.lockedin.morning.core.toast
import com.lockedin.morning.ui.theme.tone
import com.lockedin.morning.ui.theme.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.lockedin.morning.ui.theme.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.lockedin.morning.ui.theme.Text
import com.lockedin.morning.ui.text.*
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lockedin.morning.App
import com.lockedin.morning.core.Crash
import com.lockedin.morning.core.Pro
import com.lockedin.morning.core.Social
import com.lockedin.morning.ui.theme.AppCard
import com.lockedin.morning.ui.theme.GhostButton
import com.lockedin.morning.ui.theme.extra
import com.lockedin.morning.ui.theme.watch
import kotlinx.coroutines.launch

/** The privacy policy. PRIVACY.md in the repository has the same text: change both together. */
object Privacy {
    const val URL = "https://github.com/Pingobytes/Lockedin/blob/main/PRIVACY.md"
    const val UPDATED = "23 December 2026"
    val TEXT = listOf(
        "The short version" to "Locked In has no ads and no trackers. Your data stays on your phone. It goes to a server only if you turn on a feature that needs one, and this page names each of them.",
        "What stays on your phone" to "Your lessons, notes, cards, habits, goals, check-ins, study times, reading plans, exams and your marks, parked thoughts, your traffic lights, your questions for the teacher and their answers, your score guesses, your sleep answers and wake time, your letter to yourself, your picture cards, your memory palaces, your saved memory sentences, your best game scores, your reward jar and earned rewards, your start ritual list, your ordered lists, comparisons, tables and drawings, your verb drills, your time guesses, your study bingo cards, your time capsules, the mini videos that you watched, the explainer videos that you watched, the life of your exam bosses and the day that you beat them, the experiments, countries, letters, notes, puzzles, molecules and equations that you practised, your dictation list and mistakes, your podcasts and sleep stories, your talks and their results, your number scores, the program that you wrote, your face-down times, your list of things to do instead of scrolling and when you did them, your wait-to-buy list with prices, the names of the people in Keep in touch with how often and the last time, your bag lists, your planned dinners, saved meals and shopping list, your cook timers, your chores and when you did them, your books with your pages, reading time, ratings, yearly goal and saved quotes, your challenges and the days that you ticked, your three good things, your evening routine steps and sleep sound choice, your water counts, your spending log, budgets, savings goals, bills and subscriptions (you type them, and the app does not connect to a bank), your pets and plants with their care tasks, your hobbies and practice times, your trips with their lists, your dates to remember with gift ideas and renewal dates, your car and home upkeep jobs and when you did them, your Toolbox favourites, wheel options, team names, saved decisions, tally counters and stopwatch times, your Toolbox notes of where you put things, lent and borrowed items with names, where you parked, clothing sizes of you and others, watch list, places to try, recipes, wish list, bucket list and one line a day with mood, your wins, kindness cards that you drew and ticked, answers to the daily question, favourite words, riddle days, no-spend days and declutter counts, your Toolbox hours worked this week, typed exchange rates, subscriptions and net worth lines, your Toolbox brain game, typing and reading best scores and streaks, your best tap score, your gadget settings (metronome speed, level setting, lamp light, timer and game clock times), scoreboard names and scores and world clock cities, your mood log and favourite affirmations, your favourite idioms, saved dinner ideas and fridge foods with their dates, your writing goal and starred study words, your workout log and best plank time, your favourite story starters and names, your favourite team names, your star charts, reward jar, reading log and allowance, your travel journal, your priority lists, goals, decision journal and countdowns, your habits, values, strengths, self-care ticks and journal, your crosswords, mind maps, fast reader text, sums and graphs, your photos of the day with their lines, your class recordings with their marks, your night sky city, your maths results, essays with their quotes, own sentences and speaking scores, your stickers, the order of your pages, your focus music and desk clock choices, interval timer choices, outside times and sitting break setting, screen time, app list, settings and history. The text of a card leaves the phone only if you use it in a card duel, or with a feature below that needs it. Keep in touch does not read your contacts. Its Message button opens your share sheet with a short text that has the name, and you choose if you send it. When you share the shopping list, you choose where it goes. A quote picture has the quote, the book and the author. A challenge picture has the challenge text and your days, and no name. You choose where these pictures go. These lists are part of your backup file and of the Pro cloud backup. The spirit level, the compass and the night sky read the motion sensors of the phone only while their page is open, and save no readings. The night sky does not ask where you are: you pick a city. The page for QR codes does not save a Wi-Fi password. The date calculator and Morse flasher do not save what you type.",
        "The accessibility service" to "It sees which app is open, so that it can lock the phone, show the pause and block apps. In a browser it reads the address bar, to find the sites that you block. For the Shorts and Reels blocker it checks which screen is open. With Sitting break on, it also counts how long the screen is on with no break. It does not save what is on your screen, and it sends none of it anywhere.",
        "The microphone (only for silent study, the class recorder and speaking)" to "While the timer runs, your phone checks the sound for voices. It looks at a short piece of sound and then forgets it. It does not save it, send it or understand words. The microphone is off when the session ends. Android shows a green dot while it is on. The class recorder is different: it saves the sound, but only after you tap Record. While it records, you see a notification. In Speaking practice, the speech app of your phone listens after you tap the microphone. In Say it like them and Talk coach, your phone checks your voice after you tap the microphone or Start: how high, how loud and how fast it is. It does not save the sound or send it. Without these five, the app never uses the microphone.",
        "Voice: read aloud and speech to text" to "Read aloud, podcasts, sleep stories, the morning briefing, Dictation, Learn an alphabet, Speaking practice, Say it like them, Numbers by ear, the lessons and the mini videos speak. If you get the human voice, it runs on your phone and no text leaves the phone. Your phone loads it one time from Hugging Face, and that site sees your internet address, the same as in a browser. Without the human voice, Locked In gives the words to the voice app (text-to-speech) on your phone, and it chooses a voice that works without internet if there is one. The microphone button in a text field opens the speech app on your phone, and Locked In gets only the words. The voice app and the speech app are not part of Locked In. They can use the internet, and they have their own privacy policies.",
        "Friends (off until you turn it on)" to "The server gets your name, emoji, XP, streak, level and if you did today's lesson. It also keeps your friends, groups and cheers. If you join a morning challenge, it gets the days on which you finished the morning lock. If you study with a friend or a group, it gets the length, your timer and if you ended early. That friend or group sees this, the server never gets the subject, and it deletes this data after about a day. If you plan a fixed time with a friend, it keeps the days, the time, your time zone and the days on which you studied, until one of you stops the plan. Friends and people in your league or groups can see this. If you send or play a card duel, the text of its cards (questions, answers and choices), your score and your time go to the server and to that friend. The server deletes a duel after 30 days, or when you stop being friends. There is no email and no password: your phone has a random key.",
        "Instant notices (only with Friends)" to "Friends uses Firebase Cloud Messaging from Google, so that a notice arrives at once. Google gives the app on your phone a random ID, and our server keeps it. When there is news, our server sends one word to that ID, for example \"study\". The message has no names and no text. Your phone then gets the news from our server. Google can see when a message arrives and your internet address. When you turn Friends off, our server deletes the ID and the app stops this. If Friends was never on, the app does not ask Google for an ID.",
        "Shared home (off until you make or join a home)" to "The server keeps the name of your home, its code, your name and emoji, and the two lists: the items to buy, the chores, who ticked them and on which day. The people who joined with the code can see all of this, and nobody else can. If Friends is off, a shared home makes a profile on the server with only your name and emoji. When you leave, your name goes away. When the last person leaves, the server deletes the lists.",
        "AI" to "If you add your own AI key, the text of a lesson, your answers, what you write after a study session, the text of a book page that you photograph, the photo and the text of your own work in Mark my work, the photo of a timetable if you tap Let the AI read the photo, the notes of a podcast if you turn on Your AI writes the talk, what you say in Explain it back or Teach it back with the cards of that topic, your goal and the numbers for the coach go from your phone to that company (Google, Groq, OpenRouter or Anthropic). With Pro and no Gemini key, they go through our server to Google. Our server counts the requests and does not save the text. Check-in notes are never sent.",
        "AI on this phone" to "On some phones, Android has a small AI (Gemini Nano). If it is there and you did not turn it off, it works on the texts that this page names under AI, for example the text of a lesson, or on the photo in Mark my work. The work is done on your phone, and the text does not leave it. Android downloads the AI model from Google. The library from Google in this app normally sends technical usage numbers to Google. Locked In has that part taken out.",
        "Where my day went (off until you allow it)" to "With usage access, the app reads from Android which app was open and when, for the last days. It keeps the minutes of each day and the name of the app that you used most, on your phone. It sends none of it.",
        "Places (off until you add one)" to "The app saves the name, the position and the size of each place on your phone. Android and Google Play services watch if you come or go, and tell the app only that. The app does not keep a list of where you were and sends your position to no server of ours. If you search for an address, the text goes to the address service of your phone, which is from Google on most phones.",
        "Sleep and steps (off until you allow it)" to "If you allow it, the app reads your sleep times and your steps from Health Connect. It keeps the hours of sleep and the number of steps for each day on your phone, and uses them only for the page Sleep and steps and for What helps you. It writes nothing to Health Connect. It does not send these numbers to an AI, to friends, to ads or to a server. They are in a backup file that you save, and in the Pro cloud backup, which is locked with your key. To stop it, turn it off on that page. That also deletes the numbers.",
        "Stickers (NFC)" to "A sticker holds only a random name, and the name of this app. What it does is saved on your phone. The app reads a sticker only when you touch it.",
        "Quiet inbox (off until you allow it)" to "With notification access, the app sees your new notifications while you study and asks Android to hold them back until the end. It shows them on one page after that. It keeps them in memory only: it does not save their words and does not send them. It leaves calls, alarms and the people that you choose alone.",
        "Your phone calendar (off until you allow it)" to "With calendar access, the app reads the times of your events to find free hours for study. The events stay in the memory of your phone, and no server and no AI gets them. If you tap the button to put your study plan in the calendar, the app adds its own study blocks there. It changes or deletes only the blocks that it made. If your calendar belongs to an online account, for example Google, that company also gets these blocks.",
        "Study film (off until you turn it on)" to "While you study with the study film on, the front or back camera takes one small picture every few seconds, with no sound. At the end your phone makes a film from them and deletes the pictures. The film stays on your phone. It goes to another place only if you tap Share or save it in your gallery.",
        "Anki decks" to "The app reads the deck file that you choose, on your phone. It saves the cards that you bring in, and sends nothing.",
        "Speaking practice" to "Your phone's speech app listens when you tap the microphone and gives Locked In the words that it heard. Some speech apps send the sound to their company, for example Google. Locked In does not save the sound.",
        "LockedIn on the PC (off until you connect a PC)" to "The phone talks to your own PC, over the cable, wireless debugging or your Wi-Fi. No server gets any of it. The PC gets the subject or the name of the focus session, the seconds that are left, the model of the phone and your list of sites. For the page on the PC it also gets your day: study blocks, homework, exams, habits, chores and how many cards are due. The PC sends back the cards that you typed and what you ticked. These messages are encrypted with your code. Only the first message, the test and messages to an older PC program are signed but not hidden. The PC keeps your day in memory only, and saves a card only until the phone has it. Only the browser of that PC can open the page. The PC program compares the titles of your windows with your list. The titles do not leave the PC.",
        "Videos and web pages" to "Lessons load from YouTube. If you make a lesson from a link, your phone opens that page. These sites see your internet address, the same as in a browser.",
        "Pro" to "The server keeps your licence key and a code made from your phone's ID, to limit a key to 3 phones and the trial to once. If you buy Pro, Stripe handles the payment. We get your email address, to send you the key with Resend, and never your card number. The cloud backup is locked on your phone with your key. We cannot read it.",
        "Crash reports" to "If the app crashes, it asks you before it sends anything. A report has the error, the app build, the Android version and the phone model. It has no name and no ID. Reports are deleted 90 days after the last time they happen.",
        "Photos of book pages" to "When you make cards from a book page, your phone reads the text from the picture itself, with the text reader of Google Play services. Your phone downloads this reader once. A PDF that is only pictures of pages is read in the same way. The picture is never sent. Google can get technical data about its reader, for example its speed and errors, but not your picture or text. The app deletes its own photo when the text is read. Mark my work and Photo to timetable read a photo in the same way when you have no AI. With your own AI key, the page tells you that the photo goes to that company.",
        "Pictures for Label the picture" to "The app keeps a small copy of each picture in its own storage on your phone. It sends no picture to a server. A backup file that you save holds your pictures. The Pro cloud backup does not.",
        "Photos of the day and class recordings" to "The app keeps your photos of the day and your class recordings in its own storage on your phone. It sends none of them to a server. A backup file that you save holds them. The Pro cloud backup does not. When you tap Share, you choose where a file goes. In many places you need the permission of the people that you record.",
        "Barcode scanner" to "The scanner is part of Google Play services. Locked In gets only the code, not the picture. The code stays on your phone.",
        "Where the server is" to "We use Supabase for the server. We do not sell your data or share it for ads.",
        "Delete your data" to "Settings → Privacy → Delete my server data. This deletes your friends profile with all that belongs to it, your place in a shared home, and your cloud backup. Your Pro licence stays, because Pro needs it. To delete the data on your phone, uninstall the app.",
        "Children" to "Friends and Pro are for people of 13 years and older.",
        "Questions" to "Send an email to pingobytes@gmail.com.",
    )
}

@Composable
fun PrivacyPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val friends = watch { App.settings.socialOn }
    val key = watch { App.settings.proKey.isNotEmpty() }
    AppCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("Your data on the server", style = MaterialTheme.typography.titleMedium)
        Text(when {
            friends && key -> "Friends is on, and you have a Pro key. The server has your friends profile and maybe a cloud backup."
            friends -> "Friends is on. The server has your friends profile."
            key -> "You have a Pro key. The server can have a cloud backup."
            else -> "Friends is off and you have no Pro key. The server has no data about you."
        }, style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 4.dp))
        if (friends || key) {
            Spacer(Modifier.height(12.dp))
            GhostButton(if (busy) "Deleting…" else "Delete my server data", color = tone.Rose) { if (!busy) ask = true }
        }
    }
    AppCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text("Privacy policy", style = MaterialTheme.typography.titleLarge)
        Text("Last change: ${Privacy.UPDATED}", style = MaterialTheme.typography.bodySmall, color = extra.muted)
        Privacy.TEXT.forEach { (t, b) ->
            Text(t, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 14.dp))
            Text(b, style = MaterialTheme.typography.bodyMedium, color = extra.muted, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.height(14.dp))
        GhostButton("Open on the web") { openUrl(ctx, Privacy.URL) }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("Delete your server data?") },
        text = { Text("This deletes your friends profile, friends, groups, challenges, card duels and league place, your place in a shared home, and your cloud backup. It also turns off Friends and the daily cloud backup. The data on this phone stays. You cannot undo this.") },
        confirmButton = {
            TextButton(onClick = {
                ask = false; busy = true
                scope.launch {
                    val msg = try {
                        Pro.deleteCloudBackup()
                        if (App.settings.socialSecret.isNotEmpty()) Social.leave()
                        "Your server data is deleted"
                    } catch (e: Exception) { "Not deleted: ${e.message} Try again." }
                    toast(ctx, msg, true)
                    busy = false
                }
            }) { Text("Delete", color = tone.Rose) }
        },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Cancel") } },
    )
}

/** After a crash: shows the report and asks before it is sent. */
@Composable
fun CrashDialog() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var trace by remember { mutableStateOf(Crash.pending(ctx)) }
    var show by remember { mutableStateOf(false) }
    val t = trace ?: return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Locked In stopped last time") },
        text = {
            Column {
                Text("Sorry about that. Send the error, so that it can be fixed? It has the error, the app build, the Android version and the phone model. It has no name and no ID.")
                TextButton(onClick = { show = !show }) { Text(if (show) "Hide the report" else "Show the report") }
                if (show) androidx.compose.material3.Text(t, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = extra.muted,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                trace = null
                App.scope.launch {
                    val ok = try { Crash.send(ctx, t); true } catch (_: Exception) { false }
                    scope.launch { toast(ctx, if (ok) "Thank you. The report is sent." else "No connection. The app asks again next time.", true) }
                }
            }) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = { Crash.clear(ctx); trace = null }) { Text("Do not send") } },
    )
}
