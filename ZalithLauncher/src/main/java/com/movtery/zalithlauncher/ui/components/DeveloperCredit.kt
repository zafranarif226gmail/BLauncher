package com.movtery.zalithlauncher.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink

internal const val ARIF_CHANNEL = "https://youtube.com/@arif90narif?si=nHzeFV8OpzM5A22G"

internal fun creatorCreditText(): AnnotatedString = buildAnnotatedString {
    append("Made by ")
    withLink(LinkAnnotation.Url(ARIF_CHANNEL,
        styles = TextLinkStyles(style = SpanStyle(color = Color.Red, fontWeight = FontWeight.Bold)))) {
        append("Arif the gamer")
    }
    append(" and other developer")
}

@Composable
internal fun DeveloperCredit(modifier: Modifier = Modifier) {
    Text(creatorCreditText(), modifier = modifier, style = MaterialTheme.typography.bodyLarge)
}
