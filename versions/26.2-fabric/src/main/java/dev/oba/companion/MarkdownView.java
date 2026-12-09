package dev.oba.companion;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JEditorPane;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.StyleSheet;

/**
 * 把 Markdown 渲染成 Swing 能显示的富文本。
 *
 * <p>没有引任何第三方 Markdown 库：第二个 JVM 是直接从模组 jar 里拉起来的，
 * classpath 上只有我们自己的类，多一个依赖就得多一份打包与授权问题。
 * 这里只实现报告里真正会用到的语法——标题、粗体、斜体、行内代码、代码块、
 * 有序/无序列表、引用、分隔线、表格、链接——够用，且渲染结果可预测。</p>
 *
 * <p>做法是先把 Markdown 转成一段很小的 HTML，再交给 {@link JEditorPane} 的
 * {@link HTMLEditorKit} 显示。样式表在这里统一定义，深色模式换一套颜色。</p>
 */
final class MarkdownView {

    private MarkdownView() {
    }

    /** 生成一个只读、透明底、按 Markdown 排版的显示组件。 */
    static JEditorPane create(String markdown, boolean dark, boolean glass, Color fg, Color muted, int baseSize) {
        JEditorPane pane = new JEditorPane();
        pane.setEditable(false);
        pane.setBorder(null);
        pane.setContentType("text/html");
        HTMLEditorKit kit = new HTMLEditorKit();
        StyleSheet sheet = new StyleSheet();
        sheet.addStyleSheet(kit.getStyleSheet());
        sheet.addRule(bodyRule(dark, glass, fg, baseSize));
        sheet.addRule("h1 { font-size: " + (baseSize + 9) + "px; margin: 10px 0 6px 0; }");
        sheet.addRule("h2 { font-size: " + (baseSize + 5) + "px; margin: 16px 0 6px 0; }");
        sheet.addRule("h3 { font-size: " + (baseSize + 2) + "px; margin: 13px 0 5px 0; }");
        sheet.addRule("p { margin: 5px 0; }");
        sheet.addRule("ul, ol { margin: 4px 0 4px 18px; }");
        sheet.addRule("li { margin: 2px 0; }");
        sheet.addRule("code { font-family: Consolas, 'Courier New', monospace; font-size: " + (baseSize - 1) + "px; }");
        sheet.addRule("pre { font-family: Consolas, 'Courier New', monospace; font-size: " + (baseSize - 1)
                + "px; margin: 6px 0; padding: 8px; background: " + (dark ? "#22272e" : "#f2f4f7") + "; }");
        sheet.addRule("blockquote { margin: 6px 0 6px 10px; padding-left: 8px; border-left: 3px solid "
                + (dark ? "#4a5568" : "#c9d1d9") + "; }");
        sheet.addRule("hr { margin: 10px 0; }");
        sheet.addRule("table { margin: 6px 0; }");
        sheet.addRule("td, th { padding: 3px 8px; }");
        sheet.addRule("a { color: " + (dark ? "#7cc0ff" : "#1b62c4") + "; }");
        kit.setStyleSheet(sheet);
        pane.setEditorKit(kit);
        pane.setText(toHtml(markdown, dark));
        pane.setCaretPosition(0);
        if (glass) {
            pane.setOpaque(false);
            pane.setBackground(new Color(0, 0, 0, 0));
        }
        return pane;
    }

    private static String bodyRule(boolean dark, boolean glass, Color fg, int baseSize) {
        String color = dark ? "#e6e8eb" : hex(fg);
        if (glass) {
            // 玻璃底上用纯文字，不能有实心底色，否则整块卡片会变成白板
            return "body { margin: 2px 4px; color: " + color + "; font-size: " + baseSize
                    + "px; background: transparent; }";
        }
        return "body { margin: 2px 4px; color: " + color + "; font-size: " + baseSize + "px; }";
    }

    /** Markdown → HTML。只做展示，不做完整的 CommonMark。 */
    static String toHtml(String markdown, boolean dark) {
        String text = markdown == null ? "" : markdown.replace("\r\n", "\n").replace('\r', '\n');
        StringBuilder out = new StringBuilder(2048);
        out.append("<html><head></head><body>");
        String[] lines = text.split("\n", -1);
        boolean inCode = false;
        boolean inList = false;
        boolean inOrdered = false;
        boolean inTable = false;
        List<String> codeBlock = new ArrayList<String>();
        for (int i = 0; i < lines.length; i++) {
            String raw = lines[i];
            String line = raw.trim();
            if (line.startsWith("```")) {
                if (inCode) {
                    out.append("<pre>").append(escape(String.join("\n", codeBlock))).append("</pre>");
                    codeBlock.clear();
                    inCode = false;
                } else {
                    closeList(out, inList, inOrdered);
                    inList = false;
                    inOrdered = false;
                    inCode = true;
                }
                continue;
            }
            if (inCode) {
                codeBlock.add(raw);
                continue;
            }
            if (line.isEmpty()) {
                closeList(out, inList, inOrdered);
                inList = false;
                inOrdered = false;
                if (inTable) {
                    out.append("</table>");
                    inTable = false;
                }
                continue;
            }
            if (line.matches("-{3,}|\\*{3,}|_{3,}")) {
                closeList(out, inList, inOrdered);
                inList = false;
                inOrdered = false;
                out.append("<hr>");
                continue;
            }
            if (line.startsWith("|") && line.endsWith("|")) {
                closeList(out, inList, inOrdered);
                inList = false;
                inOrdered = false;
                if (isSeparatorRow(line)) {
                    continue;
                }
                if (!inTable) {
                    out.append("<table border=\"0\" cellspacing=\"0\" cellpadding=\"3\">");
                    inTable = true;
                }
                out.append("<tr>");
                for (String cell : splitRow(line)) {
                    out.append("<td>").append(inline(cell)).append("</td>");
                }
                out.append("</tr>");
                continue;
            }
            if (inTable) {
                out.append("</table>");
                inTable = false;
            }
            int hashes = headingLevel(line);
            if (hashes > 0) {
                closeList(out, inList, inOrdered);
                inList = false;
                inOrdered = false;
                String body = line.substring(hashes).trim();
                out.append("<h").append(hashes).append('>').append(inline(body))
                        .append("</h").append(hashes).append('>');
                continue;
            }
            if (line.startsWith(">")) {
                closeList(out, inList, inOrdered);
                inList = false;
                inOrdered = false;
                out.append("<blockquote>").append(inline(line.substring(1).trim())).append("</blockquote>");
                continue;
            }
            boolean ordered = line.matches("\\d+[.)]\\s+.*");
            boolean bullet = line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ");
            if (ordered || bullet) {
                if (!inList || inOrdered != ordered) {
                    closeList(out, inList, inOrdered);
                    out.append(ordered ? "<ol>" : "<ul>");
                    inList = true;
                    inOrdered = ordered;
                }
                String body = ordered ? line.replaceFirst("^\\d+[.)]\\s+", "") : line.substring(2).trim();
                out.append("<li>").append(inline(body)).append("</li>");
                continue;
            }
            closeList(out, inList, inOrdered);
            inList = false;
            inOrdered = false;
            out.append("<p>").append(inline(line)).append("</p>");
        }
        if (inCode && !codeBlock.isEmpty()) {
            out.append("<pre>").append(escape(String.join("\n", codeBlock))).append("</pre>");
        }
        closeList(out, inList, inOrdered);
        if (inTable) {
            out.append("</table>");
        }
        out.append("</body></html>");
        return out.toString();
    }

    private static void closeList(StringBuilder out, boolean inList, boolean ordered) {
        if (inList) {
            out.append(ordered ? "</ol>" : "</ul>");
        }
    }

    private static int headingLevel(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == '#') {
            n++;
        }
        if (n >= 1 && n <= 6 && n < line.length() && line.charAt(n) == ' ') {
            return n;
        }
        return 0;
    }

    private static boolean isSeparatorRow(String line) {
        String body = line.substring(1, line.length() - 1);
        for (String cell : body.split("\\|", -1)) {
            String t = cell.trim();
            if (!t.matches(":?-{2,}:?")) {
                return false;
            }
        }
        return true;
    }

    private static List<String> splitRow(String line) {
        List<String> cells = new ArrayList<String>();
        String body = line.substring(1, line.length() - 1);
        for (String cell : body.split("\\|", -1)) {
            cells.add(cell.trim());
        }
        return cells;
    }

    private static final Pattern INLINE_CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern BOLD = Pattern.compile("\\*\\*([^*]+)\\*\\*");
    private static final Pattern ITALIC = Pattern.compile("(?<!\\*)\\*([^*]+)\\*(?!\\*)");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\(([^)]+)\\)");

    /** 行内语法：先转义，再按 代码 → 链接 → 粗体 → 斜体 的顺序替换。 */
    private static String inline(String text) {
        String s = escape(text);
        StringBuilder sb = new StringBuilder(s.length() + 32);
        Matcher m = INLINE_CODE.matcher(s);
        int last = 0;
        while (m.find()) {
            sb.append(m.group(0).substring(0, 0));
            sb.append(s, last, m.start());
            sb.append("<code>").append(m.group(1)).append("</code>");
            last = m.end();
        }
        sb.append(s.substring(last));
        String withCode = sb.toString();
        withCode = replace(LINK.matcher(withCode), withCode, "<a href=\"$2\">$1</a>");
        withCode = replace(BOLD.matcher(withCode), withCode, "<b>$1</b>");
        withCode = replace(ITALIC.matcher(withCode), withCode, "<i>$1</i>");
        return withCode;
    }

    private static String replace(Matcher m, String source, String replacement) {
        StringBuilder sb = new StringBuilder(source.length() + 32);
        int last = 0;
        while (m.find()) {
            sb.append(source, last, m.start());
            sb.append(expand(m, replacement));
            last = m.end();
        }
        sb.append(source.substring(last));
        return sb.toString();
    }

    private static String expand(Matcher m, String replacement) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < replacement.length(); i++) {
            char c = replacement.charAt(i);
            if (c == '$' && i + 1 < replacement.length() && Character.isDigit(replacement.charAt(i + 1))) {
                int group = replacement.charAt(++i) - '0';
                if (group <= m.groupCount()) {
                    sb.append(m.group(group));
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escape(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&':
                    sb.append("&amp;");
                    break;
                case '<':
                    sb.append("&lt;");
                    break;
                case '>':
                    sb.append("&gt;");
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }
}
