package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.platform.TbLog;

public interface Integration {
    void register(TbLog log) throws Exception;
}
