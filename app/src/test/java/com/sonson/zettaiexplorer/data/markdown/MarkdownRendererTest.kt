package com.sonson.zettaiexplorer.data.markdown

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownRendererTest {
    private fun render(text: String, title: String = "doc.md") = renderMarkdownPage(text, title)

    @Test
    fun rendersHeadingsListsAndEmphasis() {
        val html = render("# Title\n\n- one\n- **two**\n")
        assertTrue(html.contains("<h1>Title</h1>"))
        assertTrue(html.contains("<li>one</li>"))
        assertTrue(html.contains("<strong>two</strong>"))
    }

    @Test
    fun rendersTablesAndStrikethrough() {
        val html = render("| a | b |\n|---|---|\n| 1 | 2 |\n\n~~gone~~\n")
        assertTrue(html.contains("<table>"))
        assertTrue(html.contains("<th>a</th>"))
        assertTrue(html.contains("<del>gone</del>"))
    }

    @Test
    fun rawHtmlIsShownAsTextNeverRun() {
        val html = render("<script>alert(1)</script>\n\nhello <img src=x onerror=alert(2)>")
        assertFalse(html.contains("<script>alert"))
        assertFalse(html.contains("<img src=x"))
        assertTrue(html.contains("&lt;script&gt;"))
    }

    @Test
    fun unsafeLinkSchemesAreDropped() {
        val html = render("[click](javascript:alert(1)) and [ok](https://example.com) and ![pic](images/a.png)")
        assertFalse(html.contains("javascript:"))
        assertTrue(html.contains("href=\"https://example.com\""))
        assertTrue(html.contains("src=\"images/a.png\""))
    }

    @Test
    fun theTitleIsEscapedAndTheBomIsIgnored() {
        val html = render(Char(0xFEFF) + "# Hi", title = "a<b>&\"c.md")
        assertTrue(html.contains("<title>a&lt;b&gt;&amp;&quot;c.md</title>"))
        assertTrue(html.contains("<h1>Hi</h1>"))
    }

    @Test
    fun emptyTextGivesAnEmptyPage() {
        assertTrue(render("").contains("<main></main>"))
    }

    @Test
    fun recognisesMarkdownNames() {
        assertTrue(isMarkdownName("README.md"))
        assertTrue(isMarkdownName("a.b.MARKDOWN"))
        assertFalse(isMarkdownName("notes.txt"))
        assertFalse(isMarkdownName("md"))
    }
}
