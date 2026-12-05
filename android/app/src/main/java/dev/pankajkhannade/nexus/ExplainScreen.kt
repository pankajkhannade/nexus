package dev.pankajkhannade.nexus

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Explain this screen (5 Dec 2026). One card: a colour with a word (never colour alone, never green), one
 * plain sentence that Nexus also says aloud, and one big action pinned above the bottom bar: call the child,
 * set a reminder, or OK. "Say it again" is always there; "Why?" opens the warning signs for a warning.
 */
@Composable
fun ExplainScreen(model: NexusViewModel) {
    val e = model.explanation
    if (model.explaining || e == null) {
        Centered {
            CircularProgressIndicator()
            BigCentredText(stringResource(R.string.reading_picture))
        }
        return
    }
    val child = model.explainChild()
    val action = if (e.action == ExplainAction.CALL_CHILD && child == null) ExplainAction.DONE else e.action
    ParentScaffold(onBack = model::closeExplain, above = {
        when {
            action == ExplainAction.CALL_CHILD && child != null ->
                BigButton(stringResource(R.string.explain_call, model.nameOf(child)), model::callFromExplain, Modifier.testTag("explain_action"), kind = ButtonKind.Call)
            action == ExplainAction.REMINDER && model.reminderSet == null -> {
                val at = e.remindAt!!
                val ctx = androidx.compose.ui.platform.LocalContext.current
                BigButton(
                    stringResource(R.string.explain_remind_button, whenPhrase(ctx, at, true, model.clock(), short = true)),
                    model::setExplainReminder, Modifier.testTag("explain_action"),
                )
            }
            else -> BigButton(stringResource(R.string.ok_close), model::closeExplain, Modifier.testTag("explain_action"))
        }
    }) {
        ToneBanner(e)
        Text(model.explainLine, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("explain_line"))
        model.smartLine?.let { Text("✨ $it", style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("explain_smart")) }
        if (model.smartBusy) {
            Text(stringResource(R.string.explain_thinking), style = MaterialTheme.typography.bodyLarge, color = NexusColors.OnSurfaceVariant)
        }
        model.reminderSet?.let { r ->
            val ctx = androidx.compose.ui.platform.LocalContext.current
            OutlinedPanel {
                Text(
                    stringResource(R.string.explain_reminder_set, whenPhrase(ctx, localAt(r.atMs), true, model.clock(), short = true)),
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("explain_reminder_set"),
                )
            }
        }
        if (model.reminderBlocked) {
            val who = child?.let(model::nameOf) ?: stringResource(R.string.ask_family)
            OutlinedPanel(color = NexusColors.WarningContainer) {
                Text(stringResource(R.string.explain_reminder_blocked, who), style = MaterialTheme.typography.titleMedium)
            }
        }
        BigButton(stringResource(R.string.explain_repeat), model::repeatExplanation, Modifier.testTag("explain_repeat"), kind = ButtonKind.Secondary)
        if (e.verdict.level != Level.NONE) {
            BigButton(stringResource(R.string.explain_why), model::explainWhy, Modifier.testTag("explain_why"), kind = ButtonKind.Quiet)
        }
        if (action != ExplainAction.DONE) BigButton(stringResource(R.string.ok_close), model::closeExplain, kind = ButtonKind.Quiet)
    }
}

/** The verdict colour with its icon and word. Red, amber or grey; never green. */
@Composable
private fun ToneBanner(e: Explanation) {
    val (container: Color, ink: Color) = when (e.tone) {
        Tone.RED -> NexusColors.DangerContainer to NexusColors.OnDangerContainer
        Tone.AMBER -> NexusColors.WarningContainer to NexusColors.OnWarningContainer
        Tone.NEUTRAL -> NexusColors.NeutralContainer to NexusColors.OnSurface
    }
    Surface(
        color = container,
        contentColor = ink,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().border(CardBorder, RoundedCornerShape(20.dp)).testTag("explain_tone_${e.tone.name.lowercase()}"),
    ) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(explainIcon(e.kind), fontSize = 32.sp, modifier = Modifier.clearAndSetSemantics { })
            Column { Text(stringResource(explainTitle(e.kind)), style = MaterialTheme.typography.headlineMedium, color = ink) }
        }
    }
}
