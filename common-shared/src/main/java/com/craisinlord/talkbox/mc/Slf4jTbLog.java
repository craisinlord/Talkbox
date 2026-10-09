package com.craisinlord.talkbox.mc;

import com.craisinlord.talkbox.core.platform.TbLog;
import org.slf4j.Logger;

public final class Slf4jTbLog implements TbLog {
    private final Logger logger;

    public Slf4jTbLog(Logger logger) {
        this.logger = logger;
    }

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
        if (error == null) {
            logger.error(message);
        } else {
            logger.error(message, error);
        }
    }

    @Override
    public void debug(String message) {
        logger.debug(message);
    }
}
