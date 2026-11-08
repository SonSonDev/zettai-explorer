package com.sonson.zettaiexplorer.data.markdown

import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer

private val extensions = listOf(TablesExtension.create(), StrikethroughExtension.create())
private val parser = Parser.builder().extensions(extensions).build()

// Raw HTML inside the text is shown as text and unsafe link schemes (javascript:, data:...) are dropped: a Markdown file is not a page, so
// nothing in it may run. The WebView that shows the result has JavaScript off as well.
private val renderer = HtmlRenderer.builder().extensions(extensions).escapeHtml(true).sanitizeUrls(true).build()

/** The byte-order mark some editors put first in a UTF-8 file; it is not part of the text. */
private val ByteOrderMark = Char(0xFEFF).toString()

/** Whether a file name is a Markdown document, by extension. */
fun isMarkdownName(name: String): Boolean = name.substringAfterLast('.', missingDelimiterValue = "").lowercase() in setOf("md", "markdown")

/** The Markdown [text] as a whole HTML page called [title], readable on a phone in light and dark (follows `prefers-color-scheme`). */
fun renderMarkdownPage(text: String, title: String): String {
    val body = renderer.render(parser.parse(text.removePrefix(ByteOrderMark)))
    return """<!doctype html>
<html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light dark"><title>${escape(title)}</title><style>$Css</style></head>
<body><main>$body</main></body></html>"""
}

private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

private const val Css = """
:root{--bg:#F7F4EE;--fg:#1C1B19;--muted:#5C5850;--line:#D9D4C8;--code:#ECE7DB;--link:#2F3FA0}
@media (prefers-color-scheme:dark){:root{--bg:#161513;--fg:#ECE7DD;--muted:#A8A296;--line:#3A3833;--code:#232220;--link:#9DA9FF}}
html{background:var(--bg);color:var(--fg);-webkit-text-size-adjust:100%}
body{margin:0;font:16px/1.6 system-ui,sans-serif;overflow-wrap:anywhere}
main{max-width:46rem;margin:0 auto;padding:16px}
main>:first-child{margin-top:0}
h1,h2,h3,h4,h5,h6{line-height:1.25;margin:1.4em 0 .5em}
h1{font-size:1.7em;border-bottom:1px solid var(--line);padding-bottom:.25em}
h2{font-size:1.35em;border-bottom:1px solid var(--line);padding-bottom:.2em}
a{color:var(--link)}
img{max-width:100%;height:auto}
pre,code{font-family:ui-monospace,monospace;font-size:.9em;background:var(--code);border-radius:3px}
code{padding:.1em .3em}
pre{padding:12px;overflow-x:auto}
pre code{padding:0;background:none}
blockquote{margin:1em 0;padding:0 1em;color:var(--muted);border-left:3px solid var(--line)}
table{border-collapse:collapse;display:block;overflow-x:auto}
th,td{border:1px solid var(--line);padding:6px 10px}
hr{border:0;border-top:1px solid var(--line)}
"""
