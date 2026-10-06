package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import java.util.ArrayList;
import java.util.List;

public record ReloadReport(boolean success, int loaded, long errors, long warnings, long infos, List<ContentProblems.Problem> problems,
        String failure, RunningContent running) {
    public ReloadReport {
        problems = problems == null ? List.of() : List.copyOf(problems);
        failure = failure == null ? "" : failure;
        running = running == null ? RunningContent.NONE : running;
    }

    ReloadReport withRunning(RunningContent found) {
        return new ReloadReport(success, loaded, errors, warnings, infos, problems, failure, found);
    }

    static ReloadReport failed(String failure, List<ContentProblems.Problem> problems) {
        return new ReloadReport(false, 0, 0, 0, 0, problems, failure, RunningContent.NONE);
    }

    static ReloadReport of(int loaded, ContentProblems problems) {
        return new ReloadReport(true, loaded,
                problems.count(ContentProblems.Severity.ERROR),
                problems.count(ContentProblems.Severity.WARNING),
                problems.count(ContentProblems.Severity.INFO),
                problems.all(),
                "",
                RunningContent.NONE);
    }

    public String summary() {
        if (!success) {
            return "Talkbox content reload failed, keeping the previous content: " + failure;
        }
        return "Talkbox loaded " + loaded + " content file(s): " + errors + " error(s), " + warnings + " warning(s)";
    }

    public List<String> lines(boolean includeInfo) {
        List<String> lines = new ArrayList<>();
        lines.add(summary());
        lines.addAll(running.lines());
        for (ContentProblems.Problem problem : problems) {
            if (includeInfo || problem.severity() != ContentProblems.Severity.INFO) {
                lines.add(problem.toString());
            }
        }
        return lines;
    }
}
