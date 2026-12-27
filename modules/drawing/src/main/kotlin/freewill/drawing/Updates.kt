package freewill.drawing

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import freewill.contracts.Choices
import freewill.contracts.Event
import freewill.contracts.Update

/** Whether the app looks for newer versions of itself. */
@Composable
internal fun UpdateChoice(choices: Choices, on: (Event) -> Unit) = Part("Updates") {
    SwitchRow("Look for new versions", "Once a day, on GitHub. It is the app’s only connection, and nothing is downloaded until you say so", choices.updates, line = false) { on(Event.Choose(choices.copy(updates = it))) }
    WordButton("Look now", Modifier.fillMaxWidth(), Weight.LINE, Icons.sync) { on(Event.LookForUpdate) }
}

/** Asks above everything else whether to take a newer version. */
@Composable
internal fun UpdateDialog(update: Update, on: (Event) -> Unit) = Dialog({ on(Event.LeaveUpdate) }, DialogProperties(dismissOnClickOutside = false)) { UpdateCard(update, on) }

@Composable
internal fun UpdateCard(update: Update, on: (Event) -> Unit) = Column(Modifier.clip(RoundedCornerShape(28.dp)).background(LocalPalette.current.ground).verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(16.dp)) {
    Title("Version ${update.release.version} is here")
    val percent = update.percent
    if (percent == null) Question(update, on) else Progress(percent, on)
}

@Composable
private fun Question(update: Update, on: (Event) -> Unit) {
    val size = Formatter.formatShortFileSize(LocalContext.current, update.release.bytes)
    if (update.problem.isEmpty()) Say("The download is $size. The app closes when Android installs it; open it again afterwards. The first time, Android asks whether FreeWill Phone may install updates.") else Say(update.problem)
    WordButton(if (update.problem.isEmpty()) "Update" else "Try again", Modifier.fillMaxWidth()) { on(Event.TakeUpdate) }
    WordButton("Not today", Modifier.fillMaxWidth(), Weight.LINE) { on(Event.LeaveUpdate) }
}

@Composable
private fun Progress(percent: Int, on: (Event) -> Unit) {
    Say(if (percent < 100) "Downloading, $percent%" else "Installing")
    LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth(), color = LocalPalette.current.accent, trackColor = LocalPalette.current.line)
    WordButton("Stop", Modifier.fillMaxWidth(), Weight.LINE) { on(Event.LeaveUpdate) }
}

@Composable
private fun Say(text: String) = Text(text, style = Type.body, color = LocalPalette.current.ink)
