package com.customdoll.fenghua.compat;

import java.util.UUID;

/** Implemented by Create's optional hand crank mixin. */
public interface DollHandCrank {
    boolean fenghua$available(UUID worker);
    boolean fenghua$turn(UUID worker, int rpm);
    void fenghua$release(UUID worker);
    float fenghua$angle(float partialTick);
}
