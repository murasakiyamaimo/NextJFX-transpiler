package net.murasakiyamaimo.transpiler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class SettingsParser {

    // パース結果全体を表すモデル
    public record SettingsDocument(
            Map<String, Map<String, Object>> sections,
            Map<String, List<Directive>> directives
    ) {
        public SettingsDocument {
            sections = copySections(sections);
            directives = copyDirectives(directives);
        }

        public static SettingsDocument empty() {
            return new SettingsDocument(new LinkedHashMap<>(), new LinkedHashMap<>());
        }

        public Map<String, Object> section(String name) {
            return sections.getOrDefault(name, Collections.emptyMap());
        }

        public List<Directive> directives(String sectionName) {
            return directives.getOrDefault(sectionName, Collections.emptyList());
        }

        // 例: doc.addImplement("dependencies.maven", "org.example:lib:1.0.0");
        public void addImplement(String sectionName, String value) {
            addDirective(sectionName, "implement", value);
        }

        // 例: doc.addDirective("dependencies.maven", "implement", "org.example:lib:1.0.0");
        public void addDirective(String sectionName, String keyword, String value) {
            validateSectionName(sectionName);
            validateNonBlank(keyword, "keyword");
            Objects.requireNonNull(value, "value must not be null");

            sections.computeIfAbsent(sectionName, k -> new LinkedHashMap<>());
            directives.computeIfAbsent(sectionName, k -> new ArrayList<>())
                    .add(new Directive(keyword.trim(), value));
        }

        // 例: doc.putEntry("project", "version", "0.2.0");
        public void putEntry(String sectionName, String key, Object value) {
            validateSectionName(sectionName);
            validateNonBlank(key, "key");
            validateValue(value);

            directives.computeIfAbsent(sectionName, k -> new ArrayList<>());
            sections.computeIfAbsent(sectionName, k -> new LinkedHashMap<>())
                    .put(key.trim(), value);
        }

        private static void validateSectionName(String sectionName) {
            validateNonBlank(sectionName, "sectionName");
            if (sectionName.contains("[") || sectionName.contains("]")) {
                throw new IllegalArgumentException("Invalid sectionName: " + sectionName);
            }
        }

        private static void validateNonBlank(String s, String fieldName) {
            if (s == null || s.isBlank()) {
                throw new IllegalArgumentException(fieldName + " must not be null or blank");
            }
        }

        private static void validateValue(Object value) {
            if (value == null) {
                throw new IllegalArgumentException("value must not be null");
            }
            if (!(value instanceof String || value instanceof Boolean)) {
                throw new IllegalArgumentException("Unsupported value type: " + value.getClass().getName());
            }
        }

        private static Map<String, Map<String, Object>> copySections(Map<String, Map<String, Object>> source) {
            Map<String, Map<String, Object>> result = new LinkedHashMap<>();
            if (source != null) {
                for (var entry : source.entrySet()) {
                    result.put(entry.getKey(), new LinkedHashMap<>(entry.getValue()));
                }
            }
            return result;
        }

        private static Map<String, List<Directive>> copyDirectives(Map<String, List<Directive>> source) {
            Map<String, List<Directive>> result = new LinkedHashMap<>();
            if (source != null) {
                for (var entry : source.entrySet()) {
                    result.put(entry.getKey(), new ArrayList<>(entry.getValue()));
                }
            }
            return result;
        }
    }

    // `implement "org.library:library:0.1.0"` のような文を表すモデル
    public record Directive(String keyword, String value) {}

    public SettingsDocument parse(String content) {
        if (content != null && content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }
        Map<String, Map<String, Object>> sections = new LinkedHashMap<>();
        Map<String, List<Directive>> directives = new LinkedHashMap<>();

        String currentSection = null;
        String[] lines = content.split("\\R", -1);

        for (int i = 0; i < lines.length; i++) {
            int lineNumber = i + 1;
            String line = stripComment(lines[i]).trim();

            if (line.isEmpty()) {
                continue;
            }

            // セクションヘッダ: [project], [dependencies.maven]
            if (line.startsWith("[") && line.endsWith("]")) {
                currentSection = line.substring(1, line.length() - 1).trim();
                if (currentSection.isEmpty()) {
                    throw new ParseException(lineNumber, "空のセクション名は許可されていません。");
                }
                sections.computeIfAbsent(currentSection, k -> new LinkedHashMap<>());
                directives.computeIfAbsent(currentSection, k -> new ArrayList<>());
                continue;
            }

            if (currentSection == null) {
                throw new ParseException(lineNumber, "セクション定義の前に記述があります: " + line);
            }

            // `key = value` 形式
            int eqIndex = findAssignmentIndex(line);
            if (eqIndex > 0) {
                String key = line.substring(0, eqIndex).trim();
                String rawValue = line.substring(eqIndex + 1).trim();
                if (key.isEmpty() || rawValue.isEmpty()) {
                    throw new ParseException(lineNumber, "不正なキーまたは値です: " + line);
                }
                Object value = parseValue(rawValue, lineNumber);
                sections.get(currentSection).put(key, value);
                continue;
            }

            // `implement "lucide-korel"` のようなディレクティブ形式
            Directive directive = parseDirective(line, lineNumber);
            directives.get(currentSection).add(directive);
        }

        return new SettingsDocument(sections, directives);
    }

    public SettingsDocument parseFile(Path path) throws IOException {
        String content = Files.readString(path, StandardCharsets.UTF_8);
        return parse(content);
    }

    public String toKrlString(SettingsDocument doc) {
        Objects.requireNonNull(doc, "doc must not be null");

        Set<String> allSections = new LinkedHashSet<>();
        allSections.addAll(doc.sections().keySet());
        allSections.addAll(doc.directives().keySet());

        StringBuilder sb = new StringBuilder();
        boolean firstSection = true;

        for (String section : allSections) {
            if (!firstSection) {
                sb.append("\n");
            }
            firstSection = false;

            sb.append("[").append(section).append("]\n");

            Map<String, Object> entries = doc.section(section);
            for (var entry : entries.entrySet()) {
                sb.append(entry.getKey())
                        .append(" = ")
                        .append(formatValue(entry.getValue()))
                        .append("\n");
            }

            List<Directive> sectionDirectives = doc.directives(section);
            for (Directive d : sectionDirectives) {
                sb.append(d.keyword())
                        .append(" ")
                        .append(quote(d.value()))
                        .append("\n");
            }
        }

        return sb.toString();
    }

    public void writeFile(Path path, SettingsDocument doc) throws IOException {
        Files.writeString(path, toKrlString(doc), StandardCharsets.UTF_8);
    }

    private String formatValue(Object value) {
        if (value instanceof Boolean b) {
            return Boolean.toString(b);
        }
        if (value instanceof String s) {
            // 0.1.0 のようなドット区切り数値リテラルは非クォートで出力し、それ以外は文字列リテラル化
            if (s.matches("[0-9]+(\\.[0-9]+)*")) {
                return s;
            }
            return quote(s);
        }
        throw new IllegalArgumentException("Unsupported value type: " + value.getClass().getName());
    }

    private String quote(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private Directive parseDirective(String line, int lineNumber) {
        int spaceIndex = indexOfWhitespace(line);
        if (spaceIndex <= 0) {
            throw new ParseException(lineNumber, "構文を解釈できません: " + line);
        }
        String keyword = line.substring(0, spaceIndex).trim();
        String rest = line.substring(spaceIndex).trim();
        String value = parseQuotedString(rest, lineNumber);
        return new Directive(keyword, value);
    }

    private Object parseValue(String raw, int lineNumber) {
        if (raw.startsWith("\"")) {
            return parseQuotedString(raw, lineNumber);
        }
        if ("true".equals(raw) || "false".equals(raw)) {
            return Boolean.parseBoolean(raw);
        }
        // セマンティックバージョニング（例: 0.1.0）など数値・ドット区切りトークンは文字列として保持
        if (raw.matches("[0-9]+(\\.[0-9]+)*")) {
            return raw;
        }
        throw new ParseException(lineNumber, "未対応の値リテラルです: " + raw);
    }

    private String parseQuotedString(String raw, int lineNumber) {
        if (raw.length() < 2 || !raw.startsWith("\"") || !raw.endsWith("\"")) {
            throw new ParseException(lineNumber, "ダブルクォーテーションで囲まれた文字列が必要です: " + raw);
        }
        String inner = raw.substring(1, raw.length() - 1);
        return unescape(inner, lineNumber);
    }

    private String unescape(String s, int lineNumber) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                if (i + 1 >= s.length()) {
                    throw new ParseException(lineNumber, "末尾に不正なエスケープ文字があります。");
                }
                char next = s.charAt(++i);
                switch (next) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    default -> throw new ParseException(lineNumber, "未対応のエスケープシーケンス: \\" + next);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // 文字列リテラル外の `=` を探す
    private int findAssignmentIndex(String line) {
        boolean inQuotes = false;
        boolean escaped = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\' && inQuotes) {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
                continue;
            }
            if (!inQuotes && c == '=') {
                return i;
            }
        }
        return -1;
    }

    // 文字列リテラル外の `#` 以降をコメントとして除去する
    private String stripComment(String line) {
        boolean inQuotes = false;
        boolean escaped = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\' && inQuotes) {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
                continue;
            }
            if (!inQuotes && c == '#') {
                return line.substring(0, i);
            }
        }
        return line;
    }

    private int indexOfWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    public static class ParseException extends TranspileThrow {
        public ParseException(int lineNumber, String message) {
            super("Settings Error " + lineNumber + ": " + message);
        }
    }
}