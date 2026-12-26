package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;

@FunctionalInterface
public interface BuildView {
    BuildView NONE = (id, village) -> BuildStatus.NOT_STARTED;

    BuildStatus status(TbId id, TbId village);
}
