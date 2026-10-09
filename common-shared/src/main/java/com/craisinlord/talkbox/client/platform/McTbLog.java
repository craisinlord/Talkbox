package com.craisinlord.talkbox.client.platform;

import com.craisinlord.talkbox.core.platform.TbLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class McTbLog implements TbLog {
    private final Logger logger = LoggerFactory.getLogger("Talkbox");

    @Override
    public void info(String message) {
        logger.info(message);
    }

    @Override
    public void warn(String message) {
        logger.warn(message);
    }

    @Override
    public void error(String message, Throwable error) {
        logger.error(message, error);
    }

    @Override
    public void debug(String message) {
        logger.debug(message);
    }
}
