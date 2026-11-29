package com.afitnerd.tnra.service;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.strikethrough.Strikethrough;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.BulletList;
import org.commonmark.node.Code;
import org.commonmark.node.Emphasis;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.OrderedList;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.StrongEmphasis;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Converts the markdown that post text fields are stored as into the formats the app
 * sends out: HTML for email and mrkdwn for Slack.
 *
 * <p>A single newline is treated as a line break in both, matching the editor, so posts
 * written as plain text before the rich text editor existed keep their line structure.
 */
public final class MarkdownText {

    private static final List<Extension> EXTENSIONS = List.of(StrikethroughExtension.create());

    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).build();

    // escapeHtml + sanitizeUrls: post text is member-authored, so raw HTML and
    // javascript: links must never reach a mail client as markup.
    private static final HtmlRenderer HTML_RENDERER = HtmlRenderer.builder()
        .extensions(EXTENSIONS)
        .escapeHtml(true)
        .sanitizeUrls(true)
        .softbreak("<br />\n")
        .build();

    private static final String SLACK_LIST_INDENT = "    ";

    private MarkdownText() {
    }

    /** Renders markdown as an HTML fragment. Null renders as the empty string. */
    public static String toHtml(String markdown) {
        if (markdown == null) {
            return "";
        }
        return HTML_RENDERER.render(PARSER.parse(markdown)).stripTrailing();
    }

    /** Renders markdown as Slack mrkdwn. Null renders as the empty string. */
    public static String toSlackMrkdwn(String markdown) {
        if (markdown == null) {
            return "";
        }
        return slackBlocks(PARSER.parse(markdown), "\n\n");
    }

    private static String slackBlocks(Node parent, String separator) {
        List<String> blocks = new ArrayList<>();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
            blocks.add(slackBlock(child));
        }
        return String.join(separator, blocks);
    }

    private static String slackBlock(Node block) {
        if (block instanceof Heading) {
            // Slack has no headings; bold is the closest thing. Bold inside is dropped
            // because mrkdwn bold does not nest.
            return "*" + slackInlines(block, true) + "*";
        }
        if (block instanceof BulletList || block instanceof OrderedList) {
            return slackList(block);
        }
        if (block instanceof BlockQuote) {
            return prefixLines(slackBlocks(block, "\n\n"), "> ", "> ");
        }
        if (block instanceof FencedCodeBlock code) {
            return slackCodeBlock(code.getLiteral());
        }
        if (block instanceof IndentedCodeBlock code) {
            return slackCodeBlock(code.getLiteral());
        }
        if (block instanceof ThematicBreak) {
            return "———";
        }
        if (block instanceof HtmlBlock html) {
            return escapeSlack(html.getLiteral().stripTrailing());
        }
        return slackInlines(block, false);
    }

    private static String slackList(Node list) {
        boolean tight = list instanceof BulletList bullets ? bullets.isTight() : ((OrderedList) list).isTight();
        Integer start = list instanceof OrderedList ordered ? ordered.getMarkerStartNumber() : null;
        int number = start == null ? 1 : start;

        List<String> items = new ArrayList<>();
        for (Node item = list.getFirstChild(); item != null; item = item.getNext()) {
            String marker = list instanceof OrderedList ? (number++) + ". " : "• ";
            items.add(prefixLines(slackBlocks(item, "\n"), marker, SLACK_LIST_INDENT));
        }
        return String.join(tight ? "\n" : "\n\n", items);
    }

    private static String slackCodeBlock(String literal) {
        return "```\n" + escapeSlack(literal.stripTrailing()) + "\n```";
    }

    private static String slackInlines(Node parent, boolean insideBold) {
        StringBuilder sb = new StringBuilder();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
            sb.append(slackInline(child, insideBold));
        }
        return sb.toString();
    }

    private static String slackInline(Node inline, boolean insideBold) {
        if (inline instanceof Text text) {
            return escapeSlack(text.getLiteral());
        }
        if (inline instanceof StrongEmphasis) {
            String content = slackInlines(inline, true);
            return insideBold ? content : "*" + content + "*";
        }
        if (inline instanceof Emphasis) {
            return "_" + slackInlines(inline, insideBold) + "_";
        }
        if (inline instanceof Strikethrough) {
            return "~" + slackInlines(inline, insideBold) + "~";
        }
        if (inline instanceof Code code) {
            return "`" + escapeSlack(code.getLiteral()) + "`";
        }
        if (inline instanceof SoftLineBreak || inline instanceof HardLineBreak) {
            return "\n";
        }
        if (inline instanceof Link link) {
            return slackLink(link, insideBold);
        }
        if (inline instanceof Image) {
            return slackInlines(inline, insideBold); // alt text
        }
        if (inline instanceof HtmlInline html) {
            return escapeSlack(html.getLiteral());
        }
        return slackInlines(inline, insideBold);
    }

    private static String slackLink(Link link, boolean insideBold) {
        String text = slackInlines(link, insideBold);
        String url = link.getDestination();
        if (!isSafeUrl(url)) {
            return text;
        }
        String target = escapeSlack(url).replace("|", "%7C");
        return text.equals(escapeSlack(url)) ? "<" + target + ">" : "<" + target + "|" + text + ">";
    }

    private static boolean isSafeUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:");
    }

    /** Puts {@code first} before the first line and {@code rest} before every later one. */
    private static String prefixLines(String text, String first, String rest) {
        return first + text.replace("\n", "\n" + rest);
    }

    /** Slack mrkdwn-safe escape: only HTML-style chars need encoding in text payloads. */
    static String escapeSlack(String input) {
        return input.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
