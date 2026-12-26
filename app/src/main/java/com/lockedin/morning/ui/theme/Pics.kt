package com.lockedin.morning.ui.theme

import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import com.lockedin.morning.ui.text.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

/** The data files and old settings name a picture with an emoji. The app draws its own icon for the ones that it knows. */
private val PICS: Map<String, ImageVector> = mapOf(
    "💰" to Icons.Rounded.Savings, "🧠" to Icons.Rounded.Psychology, "💪" to Icons.Rounded.FitnessCenter, "💻" to Icons.Rounded.Computer,
    "🔭" to Icons.Rounded.Biotech, "🔬" to Icons.Rounded.Biotech, "🚀" to Icons.Rounded.RocketLaunch, "🏛" to Icons.Rounded.AccountBalance,
    "🧭" to Icons.Rounded.Explore, "⚽" to Icons.Rounded.SportsSoccer, "🎓" to Icons.Rounded.School, "💼" to Icons.Rounded.Work,
    "📚" to Icons.AutoMirrored.Rounded.MenuBook, "🗣" to Icons.Rounded.Forum, "🎬" to Icons.Rounded.Flag, "🔥" to Icons.Rounded.LocalFireDepartment,
    "🌋" to Icons.Rounded.Volcano, "⏳" to Icons.Rounded.HourglassBottom, "⌛" to Icons.Rounded.HourglassBottom, "🚪" to Icons.Rounded.MeetingRoom,
    "🎯" to Icons.Rounded.TrackChanges, "💯" to Icons.Rounded.Verified, "📖" to Icons.Rounded.AutoStories, "☀" to Icons.Rounded.WbSunny,
    "🌅" to Icons.Rounded.WbSunny, "🌙" to Icons.Rounded.Bedtime, "🔓" to Icons.Rounded.LockOpen, "🛟" to Icons.Rounded.LockOpen,
    "🎉" to Icons.Rounded.EmojiEvents, "⏰" to Icons.Rounded.Alarm, "🤔" to Icons.Rounded.QuestionMark, "📡" to Icons.Rounded.WifiOff,
    "⚡" to Icons.Rounded.Bolt, "☕" to Icons.Rounded.LocalCafe, "🏆" to Icons.Rounded.EmojiEvents, "👥" to Icons.Rounded.Groups,
    "💬" to Icons.Rounded.Forum, "🌬" to Icons.Rounded.Air, "🧘" to Icons.Rounded.SelfImprovement, "🥇" to Icons.Rounded.WorkspacePremium, "✅" to Icons.Rounded.Check, "🔁" to Icons.Rounded.Refresh,
    "🚶" to Icons.AutoMirrored.Rounded.DirectionsWalk, "🎒" to Icons.Rounded.Backpack,
    "📅" to Icons.Rounded.CalendarMonth, "🗓" to Icons.Rounded.CalendarMonth, "⏱" to Icons.Rounded.Timer, "🤫" to Icons.Rounded.VolumeOff,
    "🔇" to Icons.Rounded.VolumeOff, "📷" to Icons.Rounded.PhotoCamera, "🖼" to Icons.Rounded.Image, "📝" to Icons.Rounded.EditNote,
    "✏" to Icons.Rounded.Edit, "📘" to Icons.AutoMirrored.Rounded.MenuBook, "📕" to Icons.AutoMirrored.Rounded.MenuBook, "🌱" to Icons.Rounded.Spa,
    "🧪" to Icons.Rounded.Science, "😴" to Icons.Rounded.Hotel, "🚨" to Icons.Rounded.NotificationImportant, "🤝" to Icons.Rounded.Handshake,
    "💡" to Icons.Rounded.Lightbulb, "🎨" to Icons.Rounded.Palette, "✨" to Icons.Rounded.AutoAwesome, "📱" to Icons.Rounded.Smartphone,
    "🔌" to Icons.Rounded.ElectricalServices, "❤" to Icons.Rounded.Favorite, "📄" to Icons.Rounded.Description, "🤖" to Icons.Rounded.SmartToy,
    "🗺" to Icons.Rounded.Map, "📈" to Icons.Rounded.Insights, "📊" to Icons.Rounded.BarChart, "📉" to Icons.AutoMirrored.Rounded.TrendingDown,
    "☁" to Icons.Rounded.Cloud, "📞" to Icons.Rounded.Call, "🆘" to Icons.Rounded.Sos, "👋" to Icons.Rounded.WavingHand,
    "📵" to Icons.Rounded.MobileOff, "📺" to Icons.Rounded.SmartDisplay, "🔐" to Icons.Rounded.Key, "🌧" to Icons.Rounded.WaterDrop,
    "🌊" to Icons.Rounded.Waves, "🟤" to Icons.Rounded.GraphicEq, "⚪" to Icons.Rounded.BlurOn, "🔕" to Icons.Rounded.NotificationsOff,
    "💧" to Icons.Rounded.WaterDrop, "🛏" to Icons.Rounded.Hotel, "⚠" to Icons.Rounded.Warning, "👍" to Icons.Rounded.ThumbUp,
    "🧊" to Icons.Rounded.AcUnit,
    "🌍" to Icons.Rounded.Public, "🎹" to Icons.Rounded.Piano, "👂" to Icons.Rounded.Hearing,
    "🎧" to Icons.Rounded.Headphones, "🛡" to Icons.Rounded.Shield, "🔔" to Icons.Rounded.Notifications, "🔋" to Icons.Rounded.BatteryFull,
    "🔒" to Icons.Rounded.Lock, "✍" to Icons.Rounded.Edit, "⏭" to Icons.Rounded.SkipNext, "🔎" to Icons.Rounded.Search,
    "🔍" to Icons.Rounded.Search, "🎚" to Icons.Rounded.Tune, "⚙" to Icons.Rounded.Settings, "↩" to Icons.AutoMirrored.Rounded.Undo,
    "🏦" to Icons.Rounded.AccountBalance, "🚫" to Icons.Rounded.Block, "⏸" to Icons.Rounded.Pause, "👆" to Icons.Rounded.TouchApp,
    "🟦" to Icons.Rounded.GridView, "💾" to Icons.Rounded.Save, "🛠" to Icons.Rounded.Build, "⬇" to Icons.Rounded.Download,
    "📤" to Icons.Rounded.Share, "⭐" to Icons.Rounded.Star, "💳" to Icons.Rounded.CreditCard, "🔑" to Icons.Rounded.Key,
    "📧" to Icons.Rounded.Mail, "👀" to Icons.Rounded.Visibility, "👏" to Icons.Rounded.ThumbUp, "🃏" to Icons.Rounded.Style,
    "🍽" to Icons.Rounded.Restaurant, "🛒" to Icons.Rounded.ShoppingCart, "⏲" to Icons.Rounded.Timer,
    "🧹" to Icons.Rounded.CleaningServices, "🏠" to Icons.Rounded.Home, "📥" to Icons.Rounded.Inbox, "🎥" to Icons.Rounded.Videocam, "🖥" to Icons.Rounded.DesktopWindows, "📐" to Icons.Rounded.SquareFoot,
    "🕊" to Icons.Rounded.Spa, "🟢" to Icons.Rounded.Circle,
)

/** Some emoji end with a sign that only means "in colour". */
fun pic(emoji: String): ImageVector? = PICS[emoji.trim().removeSuffix("\uFE0F")]

/** The icon for this emoji, or the emoji when there is no icon (your own paths and habits can have any emoji). */
@Composable
fun Pic(emoji: String, size: Dp = 24.dp, tint: Color = MaterialTheme.colorScheme.primary) = Box(Modifier.size(size), contentAlignment = Alignment.Center) {
    val i = pic(emoji)
    if (i != null) Icon(i, null, Modifier.size(size), tint = tint) else Text(emoji, fontSize = (size.value * 0.82f).sp, lineHeight = size.value.sp)
}

/** One large icon on a soft round ground, for a moment on the whole screen. */
@Composable
fun Medal(emoji: String, size: Dp = 88.dp, tint: Color = MaterialTheme.colorScheme.primary, modifier: Modifier = Modifier) =
    Box(modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) { Pic(emoji, size * 0.5f, tint) }

/** "📖 Bible" becomes its icon and "Bible". Text without an emoji in front, or with one that has no icon, stays as it is. */
fun splitPic(text: String): Pair<ImageVector?, String> {
    val end = text.indexOfFirst { it == ' ' }
    if (end !in 1..8) return pic(text) to (if (pic(text) != null) "" else text)
    val i = pic(text.substring(0, end)) ?: return null to text
    return i to text.substring(end).trim()
}

/** Text with a drawn icon in place of the emoji at the start. */
@Composable
fun PicText(
    text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = Color.Unspecified, textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, fontWeight: FontWeight? = null, tint: Color = color,
) {
    val (icon, words) = splitPic(text)
    if (icon == null) { Text(words, modifier, style = style, color = color, textAlign = textAlign, maxLines = maxLines, overflow = overflow, fontWeight = fontWeight); return }
    val size = (style.fontSize.value * 1.25f).dp
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(size), tint = if (tint != Color.Unspecified) tint else LocalContentColor.current)
        if (words.isNotEmpty()) { Spacer(Modifier.width(size * 0.4f)); Text(words, style = style, color = color, textAlign = textAlign, maxLines = maxLines, overflow = overflow, fontWeight = fontWeight) }
    }
}
