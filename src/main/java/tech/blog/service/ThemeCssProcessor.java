package tech.blog.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Typora 主题 CSS 适配：把「整页主题」改造成「容器内主题」。
 * 1) rewriteUrls：url(...) 相对路径重写为 /media/&lt;bucket&gt;/themes/&lt;slug&gt;/...（仅命中压缩包内实际存在的资源）
 * 2) scope：每条规则加 .sn-theme-&lt;slug&gt; 前缀，:root/html/body 收敛为容器本身，
 *    #write 替换为 :is(.vditor-reset, .sn-prose) 以同时命中 Vditor IR 与前台正文。
 * 采用轻量状态机而非完整 CSS 解析器：覆盖 Typora 主题常见的格式化 CSS；不支持 @import 与嵌套语法。
 */
public final class ThemeCssProcessor {
  private static final Pattern URL = Pattern.compile(
      "url\\(\\s*(['\"]?)([^'\")]+?)\\1\\s*\\)", Pattern.CASE_INSENSITIVE);
  private static final Pattern COMMENT = Pattern.compile("/\\*[\\s\\S]*?\\*/");

  private ThemeCssProcessor() {}

  public static String scopeClass(String slug) {
    return "sn-theme-" + slug.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "-");
  }

  /** cssDir 为主 CSS 在压缩包内的目录（无则空串）；mediaPrefix 形如 /media/blog-media/themes/juejin */
  public static String rewriteUrls(String css, String cssDir, String mediaPrefix, Set<String> assets) {
    Matcher m = URL.matcher(css);
    StringBuilder out = new StringBuilder();
    int last = 0;
    while (m.find()) {
      out.append(css, last, m.start());
      String raw = m.group(2).trim();
      String quote = m.group(1);
      String replacement = "url(" + quote + raw + quote + ")";
      if (!isExternal(raw)) {
        String pathPart = raw.split("[?#]", 2)[0];
        String suffix = raw.substring(pathPart.length());
        String resolved = normalize(cssDir.isEmpty() ? pathPart : cssDir + "/" + pathPart);
        if (assets.contains(resolved)) {
          replacement = "url(" + quote + mediaPrefix + "/" + resolved + suffix + quote + ")";
        }
      }
      out.append(replacement);
      last = m.end();
    }
    out.append(css.substring(last));
    return out.toString();
  }

  private static boolean isExternal(String raw) {
    String s = raw.toLowerCase(Locale.ROOT);
    return s.startsWith("data:") || s.startsWith("http://") || s.startsWith("https://")
        || s.startsWith("//") || s.startsWith("#") || s.contains("://");
  }

  /** 去掉 ./ 与 a/../，禁止越界到压缩包外 */
  static String normalize(String path) {
    String p = path.replace('\\', '/').replaceAll("^/+", "");
    List<String> segs = new ArrayList<>();
    for (String s : p.split("/")) {
      if (s.isEmpty() || s.equals(".")) continue;
      if (s.equals("..")) { if (!segs.isEmpty()) segs.remove(segs.size() - 1); }
      else segs.add(s);
    }
    return String.join("/", segs);
  }

  /** 规则前缀化；返回可直接注入 <style> 的 CSS */
  public static String scope(String css, String slug) {
    String cls = scopeClass(slug);
    String src = COMMENT.matcher(css).replaceAll("");
    StringBuilder out = new StringBuilder();
    StringBuilder prelude = new StringBuilder();
    // 每个未闭合的 { 对应一个 boolean：true 表示块内还能出现规则（@media 等），false 表示只是声明体
    List<Boolean> stack = new ArrayList<>();
    boolean preludeMode = true;
    char quote = 0;
    char prev = 0;

    for (int i = 0; i < src.length(); i++) {
      char c = src.charAt(i);
      if (quote != 0) {
        (preludeMode ? prelude : out).append(c);
        if (c == quote && prev != '\\') quote = 0;
        prev = c;
        continue;
      }
      if (c == '"' || c == '\'') {
        quote = c; (preludeMode ? prelude : out).append(c); prev = c; continue;
      }
      if (c == '{') {
        String p = prelude.toString().trim();
        boolean atRule = p.startsWith("@");
        out.append(atRule ? p : prefixSelectors(p, cls)).append('{');
        prelude.setLength(0);
        boolean containsRules = atRule && isContainerAtRule(p);
        stack.add(containsRules);
        preludeMode = containsRules;
        prev = c;
        continue;
      }
      if (c == '}') {
        out.append('}');
        if (!stack.isEmpty()) stack.remove(stack.size() - 1);
        prelude.setLength(0);
        preludeMode = stack.isEmpty() || stack.get(stack.size() - 1);
        prev = c;
        continue;
      }
      if (c == ';' && preludeMode) {
        // @import / @charset 之类无块语句：原样保留（上传校验已拒绝 @import）
        out.append(prelude).append(';');
        prelude.setLength(0);
        prev = c;
        continue;
      }
      (preludeMode ? prelude : out).append(c);
      prev = c;
    }
    if (preludeMode) out.append(prelude);
    return out.toString();
  }

  private static boolean isContainerAtRule(String p) {
    String s = p.toLowerCase(Locale.ROOT);
    return s.startsWith("@media") || s.startsWith("@supports") || s.startsWith("@document")
        || s.startsWith("@container") || s.startsWith("@layer");
  }

  private static String prefixSelectors(String prelude, String cls) {
    if (prelude.isBlank()) return "." + cls;
    if (prelude.startsWith("@")) return prelude;
    StringBuilder out = new StringBuilder();
    for (String part : splitTopLevel(prelude, ',')) {
      String s = part.trim();
      if (s.isEmpty()) continue;
      if (s.equals(":root") || s.equals("html") || s.equals("body")) s = "." + cls;
      else if (s.startsWith("html ") || s.startsWith("body ")) s = "." + cls + s.substring(4);
      s = s.replace("#write", ":is(.vditor-reset, .sn-prose)");
      if (out.length() > 0) out.append(", ");
      if (s.startsWith("." + cls)) out.append(s);
      else out.append('.').append(cls).append(' ').append(s);
    }
    return out.length() == 0 ? "." + cls : out.toString();
  }

  private static List<String> splitTopLevel(String s, char sep) {
    List<String> parts = new ArrayList<>();
    int depth = 0; char q = 0; int start = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (q != 0) { if (c == q) q = 0; continue; }
      if (c == '"' || c == '\'') { q = c; continue; }
      if (c == '(' || c == '[') depth++;
      else if (c == ')' || c == ']') depth--;
      else if (c == sep && depth == 0) { parts.add(s.substring(start, i)); start = i + 1; }
    }
    parts.add(s.substring(start));
    return parts;
  }
}
