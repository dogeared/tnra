package com.afitnerd.tnra.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownTextTest {

    // --- HTML ---

    @Test
    void htmlNullIsEmpty() {
        assertEquals("", MarkdownText.toHtml(null));
    }

    @Test
    void htmlRendersInlineFormatting() {
        assertEquals("<p>Some <strong>bold</strong>, <em>italic</em> and <del>gone</del></p>",
            MarkdownText.toHtml("Some **bold**, *italic* and ~~gone~~"));
    }

    @Test
    void htmlRendersBlocks() {
        String html = MarkdownText.toHtml("## Title\n\n- a\n- b\n\n1. one\n\n> quoted");

        assertTrue(html.contains("<h2>Title</h2>"));
        assertTrue(html.contains("<ul>\n<li>a</li>\n<li>b</li>\n</ul>"));
        assertTrue(html.contains("<ol>\n<li>one</li>\n</ol>"));
        assertTrue(html.contains("<blockquote>\n<p>quoted</p>\n</blockquote>"));
    }

    @Test
    void htmlKeepsSingleNewlinesAsLineBreaks() {
        // Plain-text posts from before the editor rely on this.
        assertEquals("<p>line one<br />\nline two</p>", MarkdownText.toHtml("line one\nline two"));
    }

    @Test
    void htmlEscapesRawHtml() {
        String html = MarkdownText.toHtml("<script>alert(1)</script>\n\ninline <b>tag</b>");

        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("<b>"));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void htmlDecodesEntitiesTheEditorWrites() {
        assertEquals("<p>me &amp; you &lt;3 *literal*</p>", MarkdownText.toHtml("me &amp; you &lt;3 \\*literal\\*"));
    }

    @Test
    void htmlDropsUnsafeLinkTargets() {
        String html = MarkdownText.toHtml("[click](javascript:alert(1)) [ok](https://example.com)");

        assertFalse(html.contains("javascript:"));
        assertTrue(html.contains("<a rel=\"nofollow\" href=\"https://example.com\">ok</a>"));
    }

    // --- Slack ---

    @Test
    void slackNullIsEmpty() {
        assertEquals("", MarkdownText.toSlackMrkdwn(null));
    }

    @Test
    void slackTranslatesInlineFormatting() {
        assertEquals("Some *bold*, _italic_, ~gone~ and `code`",
            MarkdownText.toSlackMrkdwn("Some **bold**, *italic*, ~~gone~~ and `code`"));
    }

    @Test
    void slackKeepsLineAndParagraphBreaks() {
        assertEquals("one\ntwo\nthree\n\nfour", MarkdownText.toSlackMrkdwn("one\ntwo  \nthree\n\nfour"));
    }

    @Test
    void slackRendersHeadingAsBoldWithoutNestingBold() {
        assertEquals("*Big news _really_*", MarkdownText.toSlackMrkdwn("## Big **news** *really*"));
    }

    @Test
    void slackRendersTightLists() {
        assertEquals("• a\n• b\n    • nested", MarkdownText.toSlackMrkdwn("- a\n- b\n  - nested"));
        assertEquals("3. three\n4. four", MarkdownText.toSlackMrkdwn("3. three\n4. four"));
    }

    @Test
    void slackRendersLooseLists() {
        assertEquals("• a\n\n• b", MarkdownText.toSlackMrkdwn("- a\n\n- b"));
        assertEquals("1. a\n\n2. b", MarkdownText.toSlackMrkdwn("1. a\n\n2. b"));
    }

    @Test
    void slackRendersBlockquote() {
        assertEquals("> quoted\n> more", MarkdownText.toSlackMrkdwn("> quoted\n> more"));
    }

    @Test
    void slackRendersCodeBlocksAndRules() {
        assertEquals("```\na &lt; b\n```", MarkdownText.toSlackMrkdwn("```\na < b\n```"));
        assertEquals("```\nindented\n```", MarkdownText.toSlackMrkdwn("    indented"));
        assertEquals("above\n\n———\n\nbelow", MarkdownText.toSlackMrkdwn("above\n\n---\n\nbelow"));
    }

    @Test
    void slackRendersLinks() {
        assertEquals("<https://example.com|site>", MarkdownText.toSlackMrkdwn("[site](https://example.com)"));
        assertEquals("<https://example.com>",
            MarkdownText.toSlackMrkdwn("[https://example.com](https://example.com)"));
        assertEquals("<mailto:a@b.co|mail>", MarkdownText.toSlackMrkdwn("[mail](mailto:a@b.co)"));
        assertEquals("<https://example.com/a%7Cb|pipe>", MarkdownText.toSlackMrkdwn("[pipe](https://example.com/a|b)"));
    }

    @Test
    void slackDropsUnsafeLinkTargets() {
        assertEquals("click", MarkdownText.toSlackMrkdwn("[click](javascript:alert(1))"));
    }

    @Test
    void slackUsesImageAltText() {
        assertEquals("a photo here", MarkdownText.toSlackMrkdwn("![a photo](https://example.com/x.png) here"));
    }

    @Test
    void slackEscapesHtmlAndDecodesEditorEntities() {
        assertEquals("&lt;div&gt;block&lt;/div&gt;", MarkdownText.toSlackMrkdwn("<div>block</div>"));
        assertEquals("inline &lt;b&gt;tag&lt;/b&gt;", MarkdownText.toSlackMrkdwn("inline <b>tag</b>"));
        // The editor stores "&" as "&amp;"; it must reach Slack escaped exactly once.
        assertEquals("me &amp; you *literal*", MarkdownText.toSlackMrkdwn("me &amp; you \\*literal\\*"));
    }
}
