package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;

public final class LintSink {
    private final TbId file;
    private final ContentProblems problems;

    LintSink(TbId file, ContentProblems problems) {
        this.file = file;
        this.problems = problems;
    }

    public static LintSink of(ParseContext ctx) {
        return new LintSink(ctx.file(), ctx.problems());
    }

    public void error(String location, String message) {
        problems.error(file, location, message);
    }

    public void warning(String location, String message) {
        problems.warning(file, location, message);
    }

    public void info(String location, String message) {
        problems.info(file, location, message);
    }

    public void report(ContentProblems.Severity severity, String location, String message) {
        if (severity == ContentProblems.Severity.ERROR) {
            error(location, message);
        } else if (severity == ContentProblems.Severity.WARNING) {
            warning(location, message);
        } else {
            info(location, message);
        }
    }

    public ParseContext context() {
        return new ParseContext(file, "", problems);
    }
}
