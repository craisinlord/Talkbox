package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.logic.Action;
import java.util.List;

public interface CompositeAction extends Action {
    List<Action> steps();
}
