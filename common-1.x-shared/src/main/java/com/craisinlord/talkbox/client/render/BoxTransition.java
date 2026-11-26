package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.screen.BoxPhase;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.ThemeAnimations;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition.Transition;
import com.mojang.blaze3d.vertex.PoseStack;

public final class BoxTransition {
    private float alpha = 1f;
    private float offsetY;
    private float scale = 1f;

    public void update(Transition transition, BoxPhase phase, float progress, AccessibilitySettings accessibility) {
        if (phase == BoxPhase.OPEN || transition == null) {
            alpha = 1f;
            offsetY = 0f;
            scale = 1f;
            return;
        }
        float clamped = Math.max(0f, Math.min(1f, progress));
        alpha = ThemeAnimations.alpha(transition, clamped);
        if (phase == BoxPhase.CLOSING && transition.kind() == ThemeDefinition.TransitionKind.NONE) {
            alpha = clamped <= 0f ? 0f : 1f;
        }
        offsetY = ThemeAnimations.offsetY(transition, clamped, accessibility);
        scale = ThemeAnimations.scale(transition, clamped, accessibility);
    }

    public float alpha() {
        return alpha;
    }

    public void apply(PoseStack pose, float pivotX, float pivotY) {
        pose.translate(0f, offsetY, 0f);
        if (scale != 1f) {
            pose.translate(pivotX, pivotY, 0f);
            pose.scale(scale, scale, 1f);
            pose.translate(-pivotX, -pivotY, 0f);
        }
    }
}
