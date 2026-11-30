package com.twoi.combatdoll.combat;

/** Shared, independent-clock milestones for the sword domain; no terrain edits before impact. */
public final class SwordArcanaTimeline {
    public static final int DURATION=220, LIFT=60, VORTEX=96, FALL=120, IMPACT=144;
    private SwordArcanaTimeline() { }
    public static float presence(float age) {
        return age<0||age>=DURATION?0:TwoIArcanaTimeline.smooth(0,22,age)*(1-TwoIArcanaTimeline.smooth(185,DURATION,age));
    }
    public static float impact(float age) {return age<IMPACT?0:(float)Math.exp(-(age-IMPACT)*.13);}
}
