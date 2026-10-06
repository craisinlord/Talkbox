package com.craisinlord.talkbox.core.present.effect;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.text.TextEffect;
import java.util.Objects;

public final class EffectRun {
    private final TbId id;
    private final TextEffect effect;
    private final int start;
    private final int count;
    private boolean failed;

    public EffectRun(TbId id, TextEffect effect, int start, int count) {
        this.id = Objects.requireNonNull(id, "id");
        this.effect = Objects.requireNonNull(effect, "effect");
        this.start = start;
        this.count = count;
    }

    public void apply(EffectScratch scratch, int charIndex) {
        if (failed) {
            return;
        }
        scratch.at(charIndex - start, count);
        try {
            effect.apply(scratch, scratch);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            scratch.reset();
            AddonErrors.report(AddonErrors.TEXT_EFFECT, id, e);
        }
    }
}
