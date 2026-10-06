package com.craisinlord.talkbox.core.platform;

public interface TbLog {
    TbLog SILENT = new TbLog() {
        @Override
        public void info(String message) {}

        @Override
        public void warn(String message) {}

        @Override
        public void error(String message, Throwable error) {}

        @Override
        public void debug(String message) {}
    };

    void info(String message);

    void warn(String message);

    void error(String message, Throwable error);

    void debug(String message);
}
