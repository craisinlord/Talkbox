package com.craisinlord.talkbox.core.typewriter;

import com.craisinlord.talkbox.core.text.StyledText;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.SplittableRandom;

final class BlipPlanner {
    private static final long SAMPLE_SALT = 0x5A3C_91E7_0B4D_2F61L;
    private static final long PITCH_SALT = 0x1F2E_3D4C_5B6A_7988L;
    private static final int NO_SAMPLE = -1;

    private record RangeSwitch(int end, VoiceProfile previous) {
    }

    private final RevealSchedule schedule;
    private final String text;
    private final VoiceSwitchResolver resolver;
    private final SplittableRandom random;
    private final Deque<RangeSwitch> activeRanges = new ArrayDeque<>();
    private final List<Blip> blips = new ArrayList<>();
    private VoiceProfile current;
    private int lastSample = NO_SAMPLE;
    private boolean hasBlipped;
    private int lastBlipMs;
    private boolean inWord;
    private int wordOrdinal = -1;
    private int wordStart;
    private int pitchedWord = -1;
    private double wordPitchUnit;

    BlipPlanner(RevealSchedule schedule, VoiceProfile voice, VoiceSwitchResolver resolver, long seed) {
        this.schedule = schedule;
        this.text = schedule.text().text();
        this.resolver = resolver;
        this.random = new SplittableRandom(seed);
        this.current = voice;
    }

    List<Blip> plan() {
        List<StyledText.Span> spans = new ArrayList<>(schedule.text().spans());
        spans.sort((a, b) -> Integer.compare(a.start(), b.start()));
        List<TimedEvent> events = schedule.events();
        int length = text.length();
        int nextSpan = 0;
        int nextEvent = 0;
        for (int i = 0; i <= length; i++) {
            while (!activeRanges.isEmpty() && activeRanges.peek().end() <= i) {
                switchTo(activeRanges.pop().previous());
            }
            while (nextSpan < spans.size() && spans.get(nextSpan).start() <= i) {
                applyRange(spans.get(nextSpan++));
            }
            while (nextEvent < events.size() && events.get(nextEvent).index() <= i) {
                StyledText.Event event = events.get(nextEvent++).event();
                VoiceProfile next = resolver.resolve(current, event.tag(), event.value(), event.attributes());
                if (next != null && next != current) {
                    switchTo(next);
                }
            }
            if (i < length) {
                consider(i);
            }
        }
        if (current.endSound().isPresent()) {
            blips.add(new Blip(schedule.totalDurationMs(), length, current.endSound().get(), NO_SAMPLE,
                    clampPitch(current.basePitch()), current.volume(), true));
        }
        return blips;
    }

    private void applyRange(StyledText.Span span) {
        int end = span.end();
        if (end <= span.start()) {
            return;
        }
        VoiceProfile next = resolver.resolve(current, span.tag(), span.value(), span.attributes());
        if (next != null && next != current) {
            activeRanges.push(new RangeSwitch(end, current));
            switchTo(next);
        }
    }

    private void switchTo(VoiceProfile next) {
        current = next;
        lastSample = NO_SAMPLE;
        pitchedWord = -1;
    }

    private void consider(int index) {
        if (Graphemes.continuesCluster(text, index)) {
            return;
        }
        int codePoint = text.codePointAt(index);
        boolean wordChar = Character.isLetterOrDigit(codePoint);
        boolean space = Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
        if (wordChar) {
            if (!inWord || isSyllabic(codePoint)) {
                wordOrdinal++;
                wordStart = index;
            }
            inWord = true;
        } else {
            inWord = false;
        }
        VoiceProfile voice = current;
        if (voice.isSilent() || (space && voice.skipSpaces()) || (!wordChar && !space && voice.skipPunctuation())) {
            return;
        }
        int timeMs = schedule.revealTimeMs(index);
        if (hasBlipped && timeMs - lastBlipMs < voice.minIntervalMs()) {
            return;
        }
        int sample = chooseSample(voice, codePoint);
        float pitch = choosePitch(voice, codePoint, wordChar);
        blips.add(new Blip(timeMs, index, voice.samples().get(sample), sample, pitch, voice.volume(), false));
        hasBlipped = true;
        lastBlipMs = timeMs;
    }

    private int chooseSample(VoiceProfile voice, int codePoint) {
        int count = voice.samples().size();
        int choice;
        if (count == 1) {
            choice = 0;
        } else if (voice.deterministic()) {
            choice = (int) Math.floorMod(mix(codePoint ^ SAMPLE_SALT), (long) count);
            if (choice == lastSample) {
                choice = (choice + 1) % count;
            }
        } else if (lastSample == NO_SAMPLE) {
            choice = random.nextInt(count);
        } else {
            choice = random.nextInt(count - 1);
            if (choice >= lastSample) {
                choice++;
            }
        }
        lastSample = choice;
        return choice;
    }

    private float choosePitch(VoiceProfile voice, int codePoint, boolean wordChar) {
        double unit;
        if (voice.pitchMode() == VoiceProfile.PitchMode.PER_WORD) {
            if (wordChar && pitchedWord != wordOrdinal) {
                wordPitchUnit = voice.deterministic() ? toUnit(mix(wordHash() ^ PITCH_SALT)) : randomUnit();
                pitchedWord = wordOrdinal;
            }
            unit = pitchedWord == -1 ? 0 : wordPitchUnit;
        } else {
            unit = voice.deterministic() ? toUnit(mix(codePoint ^ PITCH_SALT)) : randomUnit();
        }
        return clampPitch((float) (voice.basePitch() + voice.pitchVariance() * unit));
    }

    private long wordHash() {
        long hash = 1125899906842597L;
        int i = wordStart;
        while (i < text.length()) {
            int codePoint = text.codePointAt(i);
            if (!Character.isLetterOrDigit(codePoint) && !Graphemes.continuesCluster(text, i)) {
                break;
            }
            if (i > wordStart && isSyllabic(codePoint)) {
                break;
            }
            hash = hash * 31 + Character.toLowerCase(codePoint);
            i += Character.charCount(codePoint);
        }
        return hash;
    }

    private double randomUnit() {
        return random.nextDouble() * 2.0 - 1.0;
    }

    private static boolean isSyllabic(int codePoint) {
        if (Character.isIdeographic(codePoint)) {
            return true;
        }
        Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        return script == Character.UnicodeScript.HIRAGANA
                || script == Character.UnicodeScript.KATAKANA
                || script == Character.UnicodeScript.HANGUL;
    }

    private static float clampPitch(float pitch) {
        return Math.max(VoiceProfile.MIN_PITCH, Math.min(VoiceProfile.MAX_PITCH, pitch));
    }

    private static double toUnit(long hash) {
        return (hash >>> 11) * 0x1.0p-53 * 2.0 - 1.0;
    }

    private static long mix(long value) {
        long z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
