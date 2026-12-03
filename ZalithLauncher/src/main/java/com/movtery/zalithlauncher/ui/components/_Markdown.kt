/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.theme.cardColor
import org.commonmark.ext.autolink.AutolinkExtension
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text as MarkdownTextNode
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

private const val LINK_ANNOTATION_TAG = "blauncher-markdown-link"

/** Colors and emphasis used by BLauncher's Markdown document and release-note renderer. */
data class MarkdownDisplayStyle(
    val headingColor: Color,
    val codeBackground: Color,
    val tableColor: Color,
    val linkColor: Color
)

@Composable
fun MarkdownView(
    content: String,
    modifier: Modifier = Modifier,
    richTextStyle: MarkdownDisplayStyle = defaultRichTextStyle()
) {
    val parser = remember {
        Parser.builder()
            .extensions(
                listOf(
                    AutolinkExtension.create(),
                    StrikethroughExtension.create(),
                    TablesExtension.create()
                )
            )
            .build()
    }
    val document = remember(content, parser) { parser.parse(content) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        document.children().forEach { block ->
            MarkdownBlock(block, richTextStyle)
        }
    }
}

@Composable
fun defaultRichTextStyle(): MarkdownDisplayStyle = MarkdownDisplayStyle(
    headingColor = MaterialTheme.colorScheme.primary,
    codeBackground = cardColor(),
    tableColor = MaterialTheme.colorScheme.outlineVariant,
    linkColor = MaterialTheme.colorScheme.secondary
)

@Composable
private fun MarkdownBlock(block: Node, style: MarkdownDisplayStyle) {
    when (block) {
        is Heading -> {
            val textStyle = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                3 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            }.copy(color = style.headingColor, fontWeight = FontWeight.Bold)
            MarkdownText(block.toAnnotatedString(style), textStyle)
        }
        is Paragraph -> MarkdownText(block.toAnnotatedString(style))
        is BulletList -> MarkdownList(block, ordered = false, style)
        is OrderedList -> MarkdownList(block, ordered = true, style)
        is FencedCodeBlock -> MarkdownCode(block.literal, style)
        is IndentedCodeBlock -> MarkdownCode(block.literal, style)
        is BlockQuote -> Column(
            modifier = Modifier.padding(start = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            block.children().forEach { MarkdownBlock(it, style) }
        }
        is ThematicBreak -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .height(1.dp)
                .background(style.tableColor)
        )
        is HtmlBlock -> MarkdownText(AnnotatedString(block.literal))
        else -> MarkdownOtherBlock(block, style)
    }
}

@Composable
private fun MarkdownList(block: Node, ordered: Boolean, style: MarkdownDisplayStyle) {
    val items = block.children().filterIsInstance<ListItem>()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { index, item ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (ordered) "${index + 1}." else "•",
                    style = MaterialTheme.typography.bodyMedium
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.children().forEach { child ->
                        if (child is Paragraph) {
                            MarkdownText(child.toAnnotatedString(style))
                        } else {
                            MarkdownBlock(child, style)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownCode(code: String, style: MarkdownDisplayStyle) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(style.codeBackground)
            .horizontalScroll(rememberScrollState())
            .padding(8.dp)
    ) {
        Text(
            text = code,
            softWrap = false,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        )
    }
}

@Composable
private fun MarkdownOtherBlock(block: Node, style: MarkdownDisplayStyle) {
    val children = block.children()
    when (block.javaClass.simpleName) {
        "TableBlock", "TableHead", "TableBody" -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            children.forEach { MarkdownBlock(it, style) }
        }
        "TableRow" -> {
            val isHeader = block.parent?.javaClass?.simpleName == "TableHead"
            Row(modifier = Modifier.fillMaxWidth()) {
                children.forEach { cell ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isHeader) style.tableColor.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .padding(6.dp)
                    ) {
                        MarkdownBlock(cell, style)
                    }
                }
            }
        }
        else -> if (children.isEmpty()) {
            MarkdownText(block.toAnnotatedString(style))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                children.forEach { MarkdownBlock(it, style) }
            }
        }
    }
}

@Composable
private fun MarkdownText(
    text: AnnotatedString,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val uriHandler = LocalUriHandler.current
    var textLayout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val linkModifier = if (text.getStringAnnotations(LINK_ANNOTATION_TAG, 0, text.length).isEmpty()) {
        Modifier
    } else {
        Modifier.pointerInput(text, uriHandler) {
            detectTapGestures { tapOffset ->
                val offset = textLayout?.getOffsetForPosition(tapOffset) ?: return@detectTapGestures
                val end = (offset + 1).coerceAtMost(text.length)
                text.getStringAnnotations(
                    tag = LINK_ANNOTATION_TAG,
                    start = offset,
                    end = end
                ).firstOrNull()?.let { annotation ->
                    runCatching { uriHandler.openUri(annotation.item) }
                }
            }
        }
    }

    Text(
        text = text,
        modifier = linkModifier,
        style = style,
        onTextLayout = { textLayout = it }
    )
}

private fun Node.toAnnotatedString(style: MarkdownDisplayStyle): AnnotatedString =
    AnnotatedString.Builder().apply { appendInlineChildren(firstChild, style) }.toAnnotatedString()

private fun AnnotatedString.Builder.appendInlineChildren(
    first: Node?,
    style: MarkdownDisplayStyle
) {
    var node = first
    while (node != null) {
        appendInline(node, style)
        node = node.next
    }
}

private fun AnnotatedString.Builder.appendInline(node: Node, style: MarkdownDisplayStyle) {
    when (node) {
        is MarkdownTextNode -> append(node.literal)
        is Code -> withStyle(
            SpanStyle(
                fontFamily = FontFamily.Monospace,
                background = style.codeBackground
            )
        ) {
            append(node.literal)
        }
        is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
            appendInlineChildren(node.firstChild, style)
        }
        is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            appendInlineChildren(node.firstChild, style)
        }
        is Link -> {
            pushStringAnnotation(LINK_ANNOTATION_TAG, node.destination)
            withStyle(
                SpanStyle(
                    color = style.linkColor,
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.Bold
                )
            ) {
                appendInlineChildren(node.firstChild, style)
            }
            pop()
        }
        is Image -> {
            if (node.firstChild != null) {
                appendInlineChildren(node.firstChild, style)
            } else {
                append(node.destination)
            }
        }
        is SoftLineBreak -> append(' ')
        is HardLineBreak -> append('\n')
        is HtmlInline -> append(node.literal)
        else -> {
            if (node.javaClass.simpleName == "Strikethrough") {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    appendInlineChildren(node.firstChild, style)
                }
            } else {
                appendInlineChildren(node.firstChild, style)
            }
        }
    }
}

private fun Node.children(): List<Node> {
    val result = ArrayList<Node>()
    var child = firstChild
    while (child != null) {
        result += child
        child = child.next
    }
    return result
}
