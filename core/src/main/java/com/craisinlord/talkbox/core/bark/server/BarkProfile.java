package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.craisinlord.talkbox.core.bark.BarkTriggerType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

final class BarkProfile {
    private final BarkSet set;
    private final EnumSet<BarkTriggerType> types = EnumSet.noneOf(BarkTriggerType.class);
    private final EnumSet<BarkTriggerType> interrupting = EnumSet.noneOf(BarkTriggerType.class);
    private final Set<Double> radii = new TreeSet<>();
    private final List<BarkTriggerSpec.Idle> idles = new ArrayList<>();

    BarkProfile(BarkSet set) {
        this.set = set;
        for (Bark bark : set.barks()) {
            for (BarkTriggerSpec spec : bark.triggers()) {
                types.add(spec.type());
                if (bark.interrupt()) {
                    interrupting.add(spec.type());
                }
                if (spec instanceof BarkTriggerSpec.Proximity proximity) {
                    radii.add(proximity.radius());
                } else if (spec instanceof BarkTriggerSpec.Idle idle) {
                    idles.add(idle);
                }
            }
        }
    }

    BarkSet set() {
        return set;
    }

    boolean listensTo(BarkTriggerType type) {
        return types.contains(type);
    }

    boolean interruptsOn(BarkTriggerType type) {
        return interrupting.contains(type);
    }

    boolean answers(BarkTrigger trigger, double distance) {
        for (Bark bark : set.barks()) {
            for (BarkTriggerSpec spec : bark.triggers()) {
                if (spec.matches(trigger, distance)) {
                    return true;
                }
            }
        }
        return false;
    }

    Set<Double> proximityRadii() {
        return radii;
    }

    BarkTriggerSpec.Idle idle(double distance) {
        BarkTriggerSpec.Idle best = null;
        for (BarkTriggerSpec.Idle idle : idles) {
            if (BarkTriggerSpec.within(distance, idle.radius()) && (best == null || idle.minIntervalTicks() < best.minIntervalTicks())) {
                best = idle;
            }
        }
        return best;
    }
}
