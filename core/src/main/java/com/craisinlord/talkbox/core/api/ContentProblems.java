package com.craisinlord.talkbox.core.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ContentProblems {
    public enum Severity { ERROR, WARNING, INFO }

    public record Problem(Severity severity, String category, TbId file, String location, String message) {
        public Problem(Severity severity, TbId file, String location, String message) {
            this(severity, null, file, location, message);
        }

        public Problem in(String name) {
            return new Problem(severity, name, file, location, message);
        }

        @Override
        public String toString() {
            String where = file == null ? "" : file + (location == null || location.isEmpty() ? "" : " " + location);
            return severity + (where.isEmpty() ? "" : " [" + where + "]") + " " + message;
        }
    }

    private final List<Problem> problems;
    private final String category;

    public ContentProblems() {
        this(new ArrayList<>(), null);
    }

    private ContentProblems(List<Problem> problems, String category) {
        this.problems = problems;
        this.category = category;
    }

    public ContentProblems of(String fileCategory) {
        return new ContentProblems(problems, fileCategory);
    }

    public void error(TbId file, String location, String message) {
        add(new Problem(Severity.ERROR, file, location, message));
    }

    public void warning(TbId file, String location, String message) {
        add(new Problem(Severity.WARNING, file, location, message));
    }

    public void info(TbId file, String location, String message) {
        add(new Problem(Severity.INFO, file, location, message));
    }

    public void add(Problem problem) {
        Problem added = category != null && problem.category() == null && problem.file() != null ? problem.in(category) : problem;
        synchronized (problems) {
            problems.add(added);
        }
    }

    public void addAll(ContentProblems other) {
        other.all().forEach(this::add);
    }

    public List<Problem> all() {
        synchronized (problems) {
            return Collections.unmodifiableList(new ArrayList<>(problems));
        }
    }

    public boolean hasErrors() {
        return count(Severity.ERROR) > 0;
    }

    public long count(Severity severity) {
        synchronized (problems) {
            return problems.stream().filter(problem -> problem.severity() == severity).count();
        }
    }
}
