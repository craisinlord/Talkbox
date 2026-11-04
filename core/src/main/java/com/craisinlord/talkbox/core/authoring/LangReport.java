package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.markup.MarkupDiagnostic;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.MarkupResult;
import com.craisinlord.talkbox.core.markup.MarkupTags;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public record LangReport(ExportScope scope, int keys, List<String> noFallback, Map<String, List<String>> conflicts, Map<String, Language> languages,
        List<String> unreadable) {
    private static final Set<String> CUES = Set.of("action", "gesture", "emote");

    public record Language(String code, int translated, List<String> missing, List<String> unused, List<String> changed, List<String> problems) {
        public Language {
            missing = List.copyOf(missing);
            unused = List.copyOf(unused);
            changed = List.copyOf(changed);
            problems = List.copyOf(problems);
        }

        public boolean clean() {
            return missing.isEmpty() && unused.isEmpty() && changed.isEmpty() && problems.isEmpty();
        }
    }

    public LangReport {
        noFallback = List.copyOf(noFallback);
        conflicts = Collections.unmodifiableMap(new TreeMap<>(conflicts));
        languages = Collections.unmodifiableMap(new TreeMap<>(languages));
        unreadable = List.copyOf(unreadable);
    }

    public static LangReport compute(AuthoringPack pack, ExportScope scope) {
        LangKeys all = pack.langKeys();
        LangKeys keys = all.within(scope);
        List<String> noFallback = new ArrayList<>();
        Map<String, List<String>> conflicts = new TreeMap<>();
        keys.uses().forEach((key, uses) -> {
            if (keys.fallback(key).isEmpty()) {
                noFallback.add(key);
            }
            List<String> texts = TranslationLint.texts(uses);
            if (texts.size() > 1) {
                conflicts.put(key, texts);
            }
        });
        Map<String, Language> languages = new TreeMap<>();
        pack.langAssets().languages().forEach((code, entries) -> {
            Language language = language(code, entries, keys, all);
            if (language.translated() > 0 || !language.unused().isEmpty()) {
                languages.put(code, language);
            }
        });
        return new LangReport(scope, keys.uses().size(), noFallback, conflicts, languages, pack.langAssets().unreadable());
    }

    private static Language language(String code, Map<String, String> entries, LangKeys keys, LangKeys all) {
        List<String> missing = new ArrayList<>();
        List<String> changed = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        Set<String> families = new TreeSet<>();
        int translated = 0;
        for (Map.Entry<String, List<LangKeys.Use>> entry : keys.uses().entrySet()) {
            String key = entry.getKey();
            families.add(family(key));
            String text = entries.get(key);
            if (text == null) {
                missing.add(key);
                continue;
            }
            translated++;
            String fallback = keys.fallback(key).orElse(null);
            if (code.equals(LangExport.SOURCE_LANGUAGE) && fallback != null && !fallback.equals(text)) {
                changed.add(key);
            }
            problems.addAll(problems(key, text, fallback, entry.getValue()));
        }
        List<String> unused = new ArrayList<>();
        for (String key : entries.keySet()) {
            if (families.contains(family(key)) && !all.uses().containsKey(key) && !all.mentions(key)) {
                unused.add(key);
            }
        }
        return new Language(code, translated, missing, unused, changed, problems);
    }

    private static List<String> problems(String key, String text, String fallback, List<LangKeys.Use> uses) {
        List<String> problems = new ArrayList<>();
        if (text.indexOf('[') < 0 && (fallback == null || fallback.indexOf('[') < 0)) {
            return problems;
        }
        MarkupResult result = MarkupParser.strict().parse(text);
        for (MarkupDiagnostic diagnostic : result.diagnostics()) {
            if (diagnostic.isError()) {
                problems.add(key + ": column " + diagnostic.column() + ": " + diagnostic.message());
            }
        }
        if (fallback == null) {
            return problems;
        }
        List<String> expected = cues(fallback);
        List<String> found = cues(text);
        if (!expected.equals(found)) {
            problems.add(key + ": cues are " + found + ", the fallback has " + expected);
        }
        Set<String> known = new HashSet<>(valueTags(fallback));
        uses.forEach(use -> use.values().forEach(value -> ValueTags.parse(value).map(ValueTags::key).ifPresent(known::add)));
        for (StyledText.Event event : valueEvents(text)) {
            boolean own = event.tag().equals(ValueTags.PLAYER) || event.tag().equals(ValueTags.NPC)
                    || event.attributes().containsKey(ValueTags.DEFAULT_ATTRIBUTE);
            if (!own && !known.contains(ValueTags.key(event))) {
                problems.add(key + ": [" + ValueTags.key(event) + "/] is not in the fallback; add it to \"values\"");
            }
        }
        return problems;
    }

    private static List<String> cues(String markup) {
        return MarkupParser.lenient().parse(markup).text().events().stream().filter(event -> CUES.contains(event.tag()))
                .map(event -> event.tag() + "=" + event.value()).toList();
    }

    private static List<String> valueTags(String markup) {
        return valueEvents(markup).stream().map(ValueTags::key).toList();
    }

    private static List<StyledText.Event> valueEvents(String markup) {
        Set<String> names = MarkupTags.substitutionTags();
        return MarkupParser.lenient().parse(markup).text().events().stream().filter(event -> names.contains(event.tag())).toList();
    }

    private static String family(String key) {
        int first = key.indexOf('.');
        int second = first < 0 ? -1 : key.indexOf('.', first + 1);
        return second < 0 ? first < 0 ? key : key.substring(0, first) : key.substring(0, second);
    }

    public List<String> chatLines() {
        List<String> lines = new ArrayList<>();
        lines.add(keys + " translation key(s) in " + scope.describe() + ", " + noFallback.size() + " without fallback, " + conflicts.size()
                + " with different fallbacks");
        if (languages.isEmpty()) {
            lines.add("No lang files with these keys found in folder packs");
        }
        languages.values().forEach(language -> lines.add(language.code() + ": " + language.translated() + " of " + keys + " translated, "
                + language.missing().size() + " missing, " + language.unused().size() + " unused, " + language.changed().size() + " changed, "
                + language.problems().size() + " problem(s)"));
        return lines;
    }

    public String markdown() {
        StringBuilder out = new StringBuilder("# Translations of " + scope.describe() + "\n\n");
        chatLines().forEach(line -> out.append("- ").append(line).append('\n'));
        section(out, "##", "Keys without fallback", noFallback);
        Map<String, String> details = new LinkedHashMap<>();
        conflicts.forEach((key, texts) -> details.put(key, String.join("\" / \"", texts)));
        section(out, "##", "Keys with different fallbacks", details.entrySet().stream().map(e -> e.getKey() + ": \"" + e.getValue() + "\"").toList());
        section(out, "##", "Unreadable files", unreadable);
        for (Language language : languages.values()) {
            if (language.clean()) {
                continue;
            }
            out.append("\n## ").append(language.code()).append('\n');
            section(out, "###", "Missing", language.missing());
            section(out, "###", "Unused", language.unused());
            section(out, "###", "Different from the fallback", language.changed());
            section(out, "###", "Problems", language.problems());
        }
        return out.toString();
    }

    private static void section(StringBuilder out, String level, String title, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        out.append('\n').append(level).append(' ').append(title).append("\n\n");
        items.forEach(item -> out.append("- `").append(item.replace('`', '\'').replace('\n', ' ')).append("`\n"));
    }
}
