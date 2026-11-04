package com.craisinlord.talkbox.core.authoring.cli;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.authoring.AuthoringArgs;
import com.craisinlord.talkbox.core.authoring.AuthoringExports;
import com.craisinlord.talkbox.core.authoring.AuthoringPack;
import com.craisinlord.talkbox.core.authoring.AuthoringTools;
import com.craisinlord.talkbox.core.authoring.ModelFiles;
import com.craisinlord.talkbox.core.authoring.PackAssets;
import com.craisinlord.talkbox.core.authoring.watch.ProblemLocator;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.editor.web.FilesWorkspace;
import com.craisinlord.talkbox.core.editor.web.WebServer;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.DirectoryContentSource;
import com.craisinlord.talkbox.core.platform.TbLog;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CountDownLatch;

public final class TalkboxTool {
    public static final String DEFAULT_OUT = "build/talkbox-exports";
    private static final String OUT_FLAG = "--out";
    private static final String PORT_FLAG = "--port";
    private static final int MIN_PORT = 1_024;
    private static final int MAX_PORT = 65_535;
    private static final String USAGE = String.join(System.lineSeparator(),
            "Talkbox pack tool (no Minecraft needed)",
            "  lint <pack>                                   load and lint a pack; exit code 1 on errors",
            "  stats <pack> [namespace|dialogue]             line, word and node counts plus findings",
            "  export script <pack> [scope] [csv|md]         every line with stable ids, for proofreading and voice work",
            "  export graph <pack> <scope> [mermaid|html]    dialogue flowchart",
            "  export stats <pack> [scope]                   stats as Markdown",
            "  export lang <pack> [scope] [json|report]      lang file of every translate key, or a check of the lang files",
            "  export all <pack>                             every export for the whole pack",
            "  edit <pack> [--port <n>]                      prints the address of the editor page, until you stop it with Ctrl+C",
            "<pack> is a pack folder (with data/) or a folder of packs. Add --out <dir> to choose where exports go (default "
                    + DEFAULT_OUT + ").");

    private final PrintStream out;

    TalkboxTool(PrintStream out) {
        this.out = out;
    }

    public static void main(String[] args) {
        System.exit(run(System.out, args));
    }

    public static int run(PrintStream out, String... args) {
        return new TalkboxTool(out).run(args);
    }

    int run(String[] arguments) {
        List<String> args = new ArrayList<>(List.of(arguments));
        Path outDir = Path.of(DEFAULT_OUT);
        int flag = args.indexOf(OUT_FLAG);
        if (flag >= 0) {
            if (flag + 1 >= args.size()) {
                out.println("--out needs a folder");
                return 2;
            }
            outDir = Path.of(args.get(flag + 1));
            args.remove(flag + 1);
            args.remove(flag);
        }
        if (args.isEmpty() || args.get(0).equals("help") || args.get(0).equals("--help")) {
            out.println(USAGE);
            return args.isEmpty() ? 2 : 0;
        }
        String command = args.get(0);
        try {
            switch (command) {
                case "lint":
                    return lint(pack(args, 1));
                case "stats":
                    return print(tools(pack(args, 1), outDir).stats(arg(args, 2)));
                case "export":
                    return export(args, outDir);
                case "edit":
                    return edit(args);
                default:
                    out.println("Unknown command '" + command + "'");
                    out.println(USAGE);
                    return 2;
            }
        } catch (IllegalArgumentException e) {
            out.println(e.getMessage());
            return 2;
        }
    }

    private int export(List<String> args, Path outDir) {
        String kind = arg(args, 1);
        if (kind == null) {
            throw new IllegalArgumentException("export needs script, graph, stats, lang or all");
        }
        Path pack = pack(args, 2);
        AuthoringTools tools = tools(pack, outDir);
        switch (kind) {
            case "script":
                return print(tools.exportScript(arg(args, 3), arg(args, 4)));
            case "graph":
                return print(tools.exportGraph(arg(args, 3), arg(args, 4)));
            case "stats":
                return print(tools.exportStats(arg(args, 3)));
            case "lang": {
                List<String> rest = args.subList(Math.min(3, args.size()), args.size());
                AuthoringArgs parsed = AuthoringArgs.parse(String.join(" ", rest), AuthoringTools.LANG_FORMATS);
                return print(tools.exportLang(parsed.scope(), parsed.format()));
            }
            case "all":
                return exportAll(tools);
            default:
                throw new IllegalArgumentException("Unknown export '" + kind + "' (use script, graph, stats, lang or all)");
        }
    }

    private int edit(List<String> args) {
        int port = 0;
        int flag = args.indexOf(PORT_FLAG);
        if (flag >= 0) {
            String value = flag + 1 < args.size() ? args.remove(flag + 1) : "";
            if (!value.matches("[0-9]{1,5}") || Integer.parseInt(value) > MAX_PORT || Integer.parseInt(value) < MIN_PORT) {
                throw new IllegalArgumentException("--port needs a number from " + MIN_PORT + " to " + MAX_PORT);
            }
            args.remove(flag);
            port = Integer.parseInt(value);
        }
        Path folder = pack(args, 1);
        TalkboxBootstrap.init();
        try (WebServer server = WebServer.start(port, new FilesWorkspace(folder), new PrintLog(out))) {
            out.println("Editing " + folder.toAbsolutePath().normalize());
            out.println(server.address(false));
            out.println("Open the address in your browser; only this computer can. Stop with Ctrl+C.");
            new CountDownLatch(1).await();
            return 0;
        } catch (IOException e) {
            out.println("The editor page could not start: " + e.getMessage());
            return 1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 0;
        }
    }

    private record PrintLog(PrintStream out) implements TbLog {
        @Override
        public void info(String message) {
            out.println(message);
        }

        @Override
        public void warn(String message) {
            out.println(message);
        }

        @Override
        public void error(String message, Throwable error) {
            out.println(message);
            error.printStackTrace(out);
        }

        @Override
        public void debug(String message) {}
    }

    private int exportAll(AuthoringTools tools) {
        List<AuthoringTools.Outcome> outcomes = new ArrayList<>();
        outcomes.add(tools.exportScript(null, "csv"));
        outcomes.add(tools.exportScript(null, "md"));
        outcomes.add(tools.exportStats(null));
        if (tools.hasTranslations()) {
            outcomes.add(tools.exportLang(null, "json"));
            outcomes.add(tools.exportLang(null, "report"));
        }
        Set<String> namespaces = new TreeSet<>();
        tools.pack().content().dialogues().forEach(dialogue -> namespaces.add(dialogue.id().namespace()));
        for (String namespace : namespaces) {
            outcomes.add(tools.exportGraph(namespace, "mermaid"));
            outcomes.add(tools.exportGraph(namespace, "html"));
        }
        int code = 0;
        for (AuthoringTools.Outcome outcome : outcomes) {
            code = Math.max(code, print(outcome));
        }
        return code;
    }

    private int lint(Path pack) {
        AuthoringPack loaded = load(pack);
        ProblemLocator locator = ProblemLocator.scanPack(pack, ProblemLocator::readFile);
        Map<Path, ProblemLocator> packs = new java.util.LinkedHashMap<>();
        for (Path child : packFolders(pack)) {
            packs.put(child, ProblemLocator.scanPack(child, ProblemLocator::readFile));
        }
        ContentProblems problems = loaded.content().problems();
        out.println("Talkbox lint " + pack.toAbsolutePath().normalize() + ": " + loaded.content().size() + " file(s), "
                + problems.count(ContentProblems.Severity.ERROR) + " error(s), " + problems.count(ContentProblems.Severity.WARNING) + " warning(s), "
                + problems.count(ContentProblems.Severity.INFO) + " info");
        for (ContentProblems.Problem problem : problems.all()) {
            Optional<ProblemLocator.Located> located = locator.locate(problem);
            for (ProblemLocator candidate : packs.values()) {
                if (located.isEmpty()) {
                    located = candidate.locate(problem);
                }
            }
            out.println(problem + located.map(where -> "  (" + where.clipboard() + ")").orElse(""));
        }
        return problems.hasErrors() ? 1 : 0;
    }

    private int print(AuthoringTools.Outcome outcome) {
        outcome.lines().forEach(out::println);
        return outcome.success() ? 0 : 1;
    }

    private AuthoringTools tools(Path pack, Path outDir) {
        return new AuthoringTools(load(pack), AuthoringExports.unstamped(outDir.toAbsolutePath().normalize()));
    }

    public static AuthoringPack load(Path pack) {
        TalkboxBootstrap.init();
        ContentProblems listing = new ContentProblems();
        List<ContentSource> sources = new ArrayList<>();
        if (Files.isDirectory(pack.resolve("data"))) {
            sources.add(new DirectoryContentSource(pack.getFileName() == null ? "pack" : pack.getFileName().toString(), pack));
        } else {
            sources.addAll(DirectoryContentSource.packsIn("", pack, listing));
        }
        List<Path> packs = new ArrayList<>(AssetFiles.packsIn(pack));
        packs.add(0, pack);
        Map<TbId, ModelFiles.Model> models = new TreeMap<>(ModelFiles.inPack(pack));
        models.putAll(ModelFiles.inPacksFolder(pack));
        AuthoringPack loaded = AuthoringPack.loadWithAssets(sources, TalkboxBootstrap.contentLoader(PackConfig.DEFAULTS), AssetFiles.inPacks(packs))
                .withModelFiles(models.isEmpty() ? null : models);
        loaded.content().problems().addAll(listing);
        return loaded.withLangAssets(PackAssets.empty().addPack(pack).addPacksFolder(pack));
    }

    private static List<Path> packFolders(Path pack) {
        if (Files.isDirectory(pack.resolve("data"))) {
            return List.of();
        }
        List<Path> folders = new ArrayList<>();
        try (var children = Files.list(pack)) {
            children.filter(child -> Files.isDirectory(child.resolve("data"))).sorted().forEach(folders::add);
        } catch (IOException e) {
            return folders;
        }
        return folders;
    }

    private static Path pack(List<String> args, int index) {
        String value = arg(args, index);
        if (value == null) {
            throw new IllegalArgumentException("Missing <pack> folder");
        }
        Path pack = Path.of(value);
        if (!Files.isDirectory(pack)) {
            throw new IllegalArgumentException("Not a folder: " + pack.toAbsolutePath());
        }
        return pack;
    }

    private static String arg(List<String> args, int index) {
        return index < args.size() ? args.get(index) : null;
    }
}
