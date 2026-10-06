package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.lint.ContentLinter;
import com.craisinlord.talkbox.core.load.lint.LintReport;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.MergedContent;
import com.craisinlord.talkbox.core.load.template.TemplateExpander;
import com.craisinlord.talkbox.core.load.template.TemplateInstance;
import com.craisinlord.talkbox.core.load.template.TemplateSet;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

public final class ContentLoader {
    private static final int MAX_DEPTH = 64;
    private static final TypeAdapter<JsonElement> JSON = new Gson().getAdapter(JsonElement.class);

    private final LogicReader logic;
    private final Map<String, CategoryLoader<?>> loaders;
    private final ContentLinter linter;
    private final boolean skipFilesWithErrors;

    private ContentLoader(Builder builder) {
        this.logic = builder.logic;
        this.loaders = Map.copyOf(builder.loaders);
        this.linter = builder.linter;
        this.skipFilesWithErrors = builder.skipFilesWithErrors;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Set<String> categories() {
        return loaders.keySet();
    }

    public ContentSet load(ContentSource... sources) {
        return load(List.of(sources));
    }

    public ContentSet load(List<? extends ContentSource> sources) {
        return load(sources, new HashMap<>());
    }

    public ContentSet load(List<? extends ContentSource> sources, Map<ContentKey, JsonObject> trees) {
        return load(sources, trees, LoadMemo.NONE);
    }

    public ContentSet load(List<? extends ContentSource> sources, Map<ContentKey, JsonObject> trees, LoadMemo memo) {
        ContentProblems problems = new ContentProblems();
        MergedContent merged = MergedContent.merge(sources, problems);
        Map<String, Map<TbId, Object>> values = new TreeMap<>();
        Map<ContentKey, String> origins = new HashMap<>();
        for (String category : loaders.keySet()) {
            values.put(category, new TreeMap<>());
        }
        values.put(ContentCategories.TEMPLATE, new TreeMap<>());
        Map<ContentKey, JsonObject> builtIn = new HashMap<>();
        TemplateExpander.Result templates = TemplateExpander.expand(readAll(merged, ContentCategories.TEMPLATE, builtIn, problems, memo),
                readAll(merged, ContentCategories.DIALOGUE, builtIn, problems, memo), readAll(merged, ContentCategories.NPC, builtIn, problems, memo),
                problems);
        trees.putAll(builtIn);
        builtIn.keySet().removeAll(templates.failed());
        builtIn.putAll(templates.replaced());
        trees.putAll(templates.replaced());
        templates.templates().definitions().keySet().forEach(id -> trees.remove(ContentKey.template(id)));
        templates.generated().forEach((id, generated) -> trees.put(ContentKey.dialogue(id), generated.json()));
        templates.templates().definitions().forEach((id, definition) -> {
            values.get(ContentCategories.TEMPLATE).put(id, definition);
            merged.file(ContentCategories.TEMPLATE, id).ifPresent(file -> origins.put(ContentKey.template(id), file.sourceName()));
        });
        for (String category : merged.categories()) {
            if (category.equals(ContentCategories.TEMPLATE)) {
                continue;
            }
            CategoryLoader<?> loader = loaders.get(category);
            Map<TbId, ContentFile> files = merged.files(category);
            if (loader == null) {
                problems.info(null, "talkbox/" + category, "Ignored " + files.size() + " file(s): no loader is registered for category '" + category + "'");
                continue;
            }
            for (ContentFile file : files.values()) {
                ContentKey key = new ContentKey(category, file.id());
                JsonObject json = ContentCategories.BUILT_IN.contains(category) ? builtIn.get(key) : read(file, problems, memo);
                if (json != null) {
                    trees.putIfAbsent(key, json);
                }
                Object value = json == null ? null : parse(loader, file.id(), json, problems, memo);
                if (value != null) {
                    values.get(category).put(file.id(), value);
                    origins.put(key, file.sourceName());
                }
            }
        }
        templates.generated().forEach((id, generated) -> {
            Object value = parse(DialogueLoader.INSTANCE, id, generated.json(), problems, memo);
            if (value != null) {
                values.get(ContentCategories.DIALOGUE).put(id, value);
                merged.file(generated.owner().category(), generated.owner().id())
                        .ifPresent(file -> origins.put(ContentKey.dialogue(id), file.sourceName()));
            }
        });
        ContentSet content = lint(values, origins, fingerprints(trees, memo), problems, templates.templates());
        if (memo.keeps()) {
            memo.keepOnly(merged.keys(), trees.keySet());
        }
        noteGenerated(templates.templates(), problems);
        return content;
    }

    private static Map<ContentKey, String> fingerprints(Map<ContentKey, JsonObject> trees, LoadMemo memo) {
        Map<ContentKey, String> result = new HashMap<>();
        trees.forEach((key, json) -> result.put(key, memo.of(String.class, key, json, () -> Fingerprints.of(json.toString()))));
        return result;
    }

    private static Map<TbId, JsonObject> readAll(MergedContent merged, String category, Map<ContentKey, JsonObject> into, ContentProblems problems,
            LoadMemo memo) {
        Map<TbId, JsonObject> result = new TreeMap<>();
        for (ContentFile file : merged.files(category).values()) {
            JsonObject json = read(file, problems, memo);
            if (json != null) {
                result.put(file.id(), json);
                into.put(new ContentKey(category, file.id()), json);
            }
        }
        return result;
    }

    private static void noteGenerated(TemplateSet templates, ContentProblems problems) {
        Set<TbId> reported = new HashSet<>();
        for (ContentProblems.Problem problem : problems.all()) {
            if (problem.severity() != ContentProblems.Severity.INFO && problem.file() != null) {
                reported.add(problem.file());
            }
        }
        for (TemplateInstance instance : templates.instances().values()) {
            if (reported.contains(instance.dialogue())) {
                problems.of(instance.owner().category()).info(instance.owner().id(), instance.location(), "The problems of dialogue " + instance.dialogue()
                        + " may come from template " + instance.template() + ", which it was built from");
            }
        }
    }

    private static JsonObject read(ContentFile file, ContentProblems problems, LoadMemo memo) {
        String text;
        try {
            text = file.read();
        } catch (RuntimeException e) {
            problems.of(file.category()).error(file.id(), "", "Could not read file from '" + file.sourceName() + "': " + Failures.json(e));
            return null;
        }
        LoadMemo.Read read = memo.read(new ContentKey(file.category(), file.id()), text, () -> {
            ContentProblems found = new ContentProblems();
            return new LoadMemo.Read(text, object(file, text, found.of(file.category())), found);
        });
        problems.addAll(read.problems());
        return read.tree();
    }

    private static JsonObject object(ContentFile file, String text, ContentProblems problems) {
        JsonElement json;
        try {
            json = parseStrict(text);
        } catch (IOException | RuntimeException e) {
            problems.error(file.id(), "", "Invalid JSON: " + Failures.json(e));
            return null;
        }
        if (!json.isJsonObject()) {
            problems.error(file.id(), "", "A " + file.category() + " file must contain a JSON object");
            return null;
        }
        return json.getAsJsonObject();
    }

    private Object parse(CategoryLoader<?> loader, TbId id, JsonObject json, ContentProblems problems, LoadMemo memo) {
        if (!memo.keeps() || !ContentCategories.ALL.contains(loader.category())) {
            return parse(loader, id, memo.keeps() ? json.deepCopy() : json, problems.of(loader.category()));
        }
        LoadMemo.Parsed parsed = memo.of(LoadMemo.Parsed.class, new ContentKey(loader.category(), id), json, () -> {
            ContentProblems found = new ContentProblems();
            return new LoadMemo.Parsed(parse(loader, id, json, found.of(loader.category())), found);
        });
        problems.addAll(parsed.problems());
        return parsed.value();
    }

    private Object parse(CategoryLoader<?> loader, TbId id, JsonObject json, ContentProblems problems) {
        ParseContext ctx = new ParseContext(id, "", problems);
        try {
            JsonObject upgraded = loader.formats().upgrade(json, ctx);
            Object value = loader.parse(upgraded, ctx, logic);
            if (value == null) {
                problems.error(id, "", "The " + loader.category() + " loader produced nothing");
            }
            return value;
        } catch (ContentException e) {
            problems.error(id, Failures.location(e, id), Failures.message(e));
        } catch (RuntimeException e) {
            problems.error(id, "", "Unexpected error while loading: " + Failures.unexpected(e));
        }
        return null;
    }

    public static JsonElement parseStrict(String text) throws IOException {
        requireShallow(text);
        JsonReader reader = new JsonReader(new StringReader(text));
        reader.setLenient(false);
        JsonElement element = JSON.read(reader);
        if (reader.peek() != JsonToken.END_DOCUMENT) {
            throw new IOException("Unexpected content after the end of the JSON value at " + reader.getPath());
        }
        return element;
    }

    private static void requireShallow(String text) throws IOException {
        int depth = 0;
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '\\') {
                    i++;
                } else {
                    quoted = c != '"';
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == '{' || c == '[') {
                if (++depth > MAX_DEPTH) {
                    throw new IOException("It is nested more than " + MAX_DEPTH + " levels deep");
                }
            } else if (c == '}' || c == ']') {
                depth--;
            }
        }
    }

    private ContentSet lint(Map<String, Map<TbId, Object>> values, Map<ContentKey, String> origins, Map<ContentKey, String> fingerprints,
            ContentProblems problems, TemplateSet templates) {
        while (true) {
            ContentSet current = new ContentSet(values, origins, fingerprints, problems, templates);
            LintReport report = linter.lint(current);
            for (CategoryLoader<?> loader : loaders.values()) {
                if (!ContentCategories.BUILT_IN.contains(loader.category())) {
                    validate(loader, current, report);
                }
            }
            Set<ContentKey> failing = skipFilesWithErrors ? report.failing() : Set.of();
            if (failing.isEmpty()) {
                for (ContentKey key : report.keys()) {
                    report.copyTo(key, problems);
                }
                return current;
            }
            for (ContentKey key : failing) {
                report.copyTo(key, problems);
                problems.of(key.category()).error(key.id(), "", "Skipped this " + key.category() + " because of the errors above");
                values.get(key.category()).remove(key.id());
                origins.remove(key);
            }
        }
    }

    private static <T> void validate(CategoryLoader<T> loader, ContentSet content, LintReport report) {
        for (Map.Entry<TbId, T> entry : content.all(loader).entrySet()) {
            ContentKey key = new ContentKey(loader.category(), entry.getKey());
            ParseContext ctx = report.sink(key).context();
            try {
                loader.validate(entry.getValue(), content, ctx);
            } catch (RuntimeException e) {
                ctx.problems().error(key.id(), "", "Unexpected error while validating: " + Failures.unexpected(e));
            }
        }
    }

    public static final class Builder {
        private final Map<String, CategoryLoader<?>> loaders = new LinkedHashMap<>();
        private LogicReader logic = LogicReader.REGISTRIES;
        private ContentLinter linter = ContentLinter.standard();
        private boolean skipFilesWithErrors = true;

        private Builder() {
            loaders.put(NpcLoader.INSTANCE.category(), NpcLoader.INSTANCE);
            loaders.put(DialogueLoader.INSTANCE.category(), DialogueLoader.INSTANCE);
        }

        public Builder logic(LogicReader logic) {
            this.logic = Objects.requireNonNull(logic, "logic");
            return this;
        }

        public Builder category(CategoryLoader<?> loader) {
            String category = Objects.requireNonNull(loader, "loader").category();
            if (loaders.containsKey(category)) {
                throw new IllegalStateException("A loader for category '" + category + "' is already present");
            }
            loaders.put(category, loader);
            return this;
        }

        public Builder categories(CategoryLoaders registry) {
            for (CategoryLoader<?> loader : registry.all()) {
                category(loader);
            }
            return this;
        }

        public Builder linter(ContentLinter linter) {
            this.linter = Objects.requireNonNull(linter, "linter");
            return this;
        }

        public Builder skipFilesWithErrors(boolean skip) {
            this.skipFilesWithErrors = skip;
            return this;
        }

        public ContentLoader build() {
            return new ContentLoader(this);
        }
    }
}
