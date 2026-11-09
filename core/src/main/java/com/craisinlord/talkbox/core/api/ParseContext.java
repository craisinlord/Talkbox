package com.craisinlord.talkbox.core.api;

public record ParseContext(TbId file, String location, ContentProblems problems) {
    public String defaultNamespace() {
        return file == null ? TbId.DEFAULT_NAMESPACE : file.namespace();
    }

    public ParseContext at(String child) {
        String next = location == null || location.isEmpty() ? child : location + "." + child;
        return new ParseContext(file, next, problems);
    }

    public ParseContext at(int index) {
        return new ParseContext(file, (location == null ? "" : location) + "[" + index + "]", problems);
    }

    public ContentException fail(String message) {
        return new ContentException(describe(), message);
    }

    public void warn(String message) {
        problems.warning(file, location, message);
    }

    public void error(String message) {
        problems.error(file, location, message);
    }

    public void info(String message) {
        problems.info(file, location, message);
    }

    public String describe() {
        String where = location == null ? "" : location;
        return file == null ? where : file + (where.isEmpty() ? "" : " " + where);
    }
}
