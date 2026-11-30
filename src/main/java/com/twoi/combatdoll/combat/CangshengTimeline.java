package com.twoi.combatdoll.combat;

import static com.twoi.combatdoll.combat.TwoIArcanaTimeline.smooth;

/** Shared cue sheet for the creature, its projection and its two server-side sound cues. */
public final class CangshengTimeline {
    public static final int CALL = 98, LAUNCH = 126, APEX = 143, CONTACT = 160, END = 220;

    private CangshengTimeline() {}

    public static float mouth(float age) {
        // The voice has two syllables starting 0.05 and 0.72 seconds into the cue.
        float t = age - CALL;
        float first = smooth(0, 4, t) * (1 - smooth(10, 17, t));
        float answer = smooth(14, 19, t) * (1 - smooth(28, 37, t));
        return Math.max(.75F * first, answer);
    }

    public static float attackPose(float age) {
        if (age < CALL) return .25F * smooth(76, CALL, age);
        if (age < LAUNCH) return .25F + .21F * smooth(CALL, LAUNCH, age);
        if (age < APEX) return .46F + .20F * smooth(LAUNCH, APEX, age);
        if (age < CONTACT) return .66F + .18F * smooth(APEX, CONTACT, age);
        return .84F + .16F * smooth(CONTACT, 194, age);
    }
}
