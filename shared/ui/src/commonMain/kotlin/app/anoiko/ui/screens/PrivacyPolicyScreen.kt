// SPDX-License-Identifier: GPL-3.0-or-later
package app.anoiko.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.anoiko.ui.PolicyBlock
import app.anoiko.ui.PolicyText
import app.anoiko.ui.components.ScreenHeader
import app.anoiko.ui.theme.Anoiko

/** The privacy policy, bundled with the app so it can be read offline. [markdown] is PRIVACY.md. */
@Composable
fun PrivacyPolicyScreen(markdown: String, onBack: () -> Unit) {
    val blocks = remember(markdown) { PolicyText.parse(markdown) }

    Column(Modifier.fillMaxSize().background(Anoiko.colors.background).safeDrawingPadding()) {
        ScreenHeader("Privacy policy", onBack)
        // Selectable, so the contact address can be copied.
        SelectionContainer(Modifier.weight(1f)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                blocks.forEach { Block(it) }
            }
        }
    }
}

@Composable
private fun Block(block: PolicyBlock) {
    val text = styled(block)
    val body = Anoiko.type.body.copy(fontSize = 15.sp, lineHeight = 23.sp)
    when (block.kind) {
        PolicyBlock.Kind.TITLE -> Unit // the screen's header already says it
        PolicyBlock.Kind.HEADING -> Text(
            text,
            style = Anoiko.type.title.copy(fontSize = 19.sp, lineHeight = 26.sp, fontWeight = FontWeight.Normal),
            color = Anoiko.colors.text,
            modifier = Modifier.padding(top = 14.dp).semantics { heading() },
        )
        PolicyBlock.Kind.PARAGRAPH -> Text(text, style = body, color = Anoiko.colors.muted)
        PolicyBlock.Kind.BULLET -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("•", style = body, color = Anoiko.colors.goldText)
            Text(text, style = body, color = Anoiko.colors.muted)
        }
    }
}

@Composable
private fun styled(block: PolicyBlock): AnnotatedString {
    val strong = SpanStyle(color = Anoiko.colors.text, fontWeight = FontWeight.SemiBold)
    return buildAnnotatedString {
        block.spans.forEach { span ->
            if (span.bold) withStyle(strong) { append(span.text) } else append(span.text)
        }
    }
}
