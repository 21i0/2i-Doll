package com.twoi.combatdoll.client;

import com.twoi.combatdoll.combat.TwoIArcanaTimeline;
import com.twoi.combatdoll.client.TwoIArcanaRenderer.Mesh;
import net.minecraft.world.phys.Vec3;

import static com.twoi.combatdoll.combat.TwoIArcanaTimeline.smooth;

/** A world-space arm rig, with the suckers mounted on its rotating oral surface. */
final class ScarletOctopus {
    static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 LIGHT = new Vec3(-.42, .78, -.44).normalize();
    private static final double TAU = Math.PI * 2;
    private static final int RIFT_SEGMENTS = 32;
    private static final double[] RIFT_COS = circle(RIFT_SEGMENTS, false), RIFT_SIN = circle(RIFT_SEGMENTS, true);
    private static final AxisTable LOW_SKIN = new AxisTable(8), MEDIUM_SKIN = new AxisTable(10), HIGH_SKIN = new AxisTable(12);
    private static final CupRing LOW_CUP = new CupRing(6), HIGH_CUP = new CupRing(8);
    private static final Rest[] REST = {
            new Rest(18.5, -10.4, 6.0, 3.0, 1.3, 2.43, -.15),
            new Rest(14.5, -11.9, -.9, 1.1, 7.2, 1.72, .56),
            new Rest(8.8, 8.9, 4.2, 4.4, -4.3, 1.64, -.83),
            new Rest(9.8, 7.6, -4.8, 3.8, 3.1, 2.68, .77),
            new Rest(12.7, 2.4, 7.5, -3.2, .25, 1.84, -.21),
            new Rest(11.3, -.9, 6.2, 4.5, -.6, 1.48, .65),
            new Rest(12.4, 9.4, 3.2, 1.2, 4.8, 2.27, -.56),
            new Rest(13.8, 10.3, 5.1, 2.4, -1.2, 2.52, .13)
    };
    private final Vec3[] curve = new Vec3[35];
    private final double[][] rings = {new double[36], new double[36]};
    private final float[][] shades = {new float[12], new float[12]};
    private final double[][] cups = {new double[24], new double[24], new double[24]};

    private record Rest(double reach, double spread, double lift, double bend, double arch, double curl, double roll) { }

    private record CupRing(double[] x, double[] y) {
        CupRing(int sides) { this(circle(sides, false), circle(sides, true)); }
    }

    private static double[] circle(int steps, boolean sin) {
        double[] values = new double[steps];
        for (int i = 0; i < steps; i++) values[i] = sin ? Math.sin(i * TAU / steps) : Math.cos(i * TAU / steps);
        return values;
    }

    private record AxisTable(double[] ringA, double[] ringB, double[] normalA, double[] normalB) {
        AxisTable(int sides) {
            this(new double[sides], new double[sides], new double[sides], new double[sides]);
            for (int j = 0; j < sides; j++) {
                double angle = (j - .5) * TAU / sides;
                ringA[j] = Math.sin(angle);
                double b = Math.cos(angle);
                ringB[j] = b > 0 ? Math.min(b, .73) * .77 : b * .95;
                normalA[j] = b > .75 ? ringA[j] * .20 : ringA[j];
                normalB[j] = Math.copySign(Math.sqrt(1 - normalA[j] * normalA[j]), b);
            }
        }
    }

    static void rift(Mesh mesh, Vec3 mouth, Vec3 u, Vec3 v, Vec3 normal,
                     float radius, float open, float alpha, float age, int seed, boolean rim) {
        double width = radius * (.18 * Math.sqrt(open) + .82 * open);
        double height = radius * (.69 + .04 * Math.sin(seed)) * Math.sqrt(open);
        Vec3 well = mouth.add(normal.scale(-3.2));
        Vec3[] edge = new Vec3[RIFT_SEGMENTS];
        for (int i = 0; i < edge.length; i++) {
            double x = RIFT_COS[i], y = RIFT_SIN[i], angle = i * TAU / edge.length;
            double split = 1 + .048 * Math.sin(angle * 3 + seed) + .019 * Math.cos(angle * 5 - seed);
            edge[i] = u.scale(x * width * split).add(v.scale(y * height * split));
        }
        for (int i = 0; i < edge.length; i++) {
            int next = (i + 1) % edge.length;
            Vec3 a = edge[i], b = edge[next];
            Vec3 lipA = mouth.add(a), lipB = mouth.add(b);
            double angle = i * TAU / edge.length;
            double energy = .47 + .34 * Math.sin(angle - age * .043 + seed) + .19 * Math.sin(angle * 3 + seed * 1.21);
            double glint = Math.pow(Math.max(0, Math.sin(angle + .8)), 7) * (.44 + .56 * energy);
            if (!rim) {
                Vec3 farA = well.add(a.scale(.65)), farB = well.add(b.scale(.65));
                Vec3 shelf = mouth.add(normal.scale(-1.38));
                Vec3 nearA = shelf.add(a.scale(.90)), nearB = shelf.add(b.scale(.90));
                quadTint(mesh, well, farA, farB, well, normal, 0x010103, 0x050208, alpha);
                quadTint(mesh, farA, nearA, nearB, farB, normal, 0x050208, mix(0x0C0612, 0x331625, energy), alpha);
                quadTint(mesh, nearA, lipA, lipB, nearB, normal, mix(0x0C0612, 0x331625, energy),
                        mix(0x231321, 0x4E2D42, energy), alpha);
            } else {
                Vec3 crest = mouth.add(normal.scale(.29)), apron = mouth.add(normal.scale(-.33));
                Vec3 crestA = crest.add(a.scale(1.055)), crestB = crest.add(b.scale(1.055));
                Vec3 curveA = crest.add(a.scale(1.114)).add(normal.scale(-.13));
                Vec3 curveB = crest.add(b.scale(1.114)).add(normal.scale(-.13));
                Vec3 outerA = apron.add(a.scale(1.22)), outerB = apron.add(b.scale(1.22));
                int highlight = mix(0x341B32, 0x915365, glint);
                quadTint(mesh, lipA, crestA, crestB, lipB, normal, 0x241424, highlight, alpha);
                quadTint(mesh, crestA, curveA, curveB, crestB, normal, highlight, mix(0x281627, 0x533044, energy), alpha);
                quadTint(mesh, curveA, outerA, outerB, curveB, normal, mix(0x281627, 0x533044, energy), 0x0D0811, alpha);
                if (i % 7 == seed % 7 && open > .45F) {
                    Vec3 ash = mouth.add(a.scale(1.26 + .06 * Math.sin(i + age * .07))).add(normal.scale(.18));
                    Vec3 drift = ash.add(u.scale(-.07 - glint * .16)).add(v.scale(.08 + glint * .22));
                    mesh.beam(ash, drift, .019F, 0x995267, alpha * (float)(.17 + energy * .35));
                }
            }
        }
    }

    /** One contact pose per shared wave; the body follows through after the distal segment has landed. */
    void arm(Mesh mesh, Vec3 root, Vec3 normal, Vec3 right, Vec3 forward, Vec3 ground,
             float age, float emerge, float alpha, int wave, int quality, boolean paired, boolean upper) {
        int tick = TwoIArcanaTimeline.bookSlamTick(wave);
        float gather = smooth(tick - 15, tick - 6, age) * (1 - smooth(tick - 5, tick, age));
        float cast = smooth(tick - 6, tick, age) * (1 - smooth(tick + 2, tick + 10, age));
        float snap = smooth(tick + 2, tick + 6, age) * (1 - smooth(tick + 6, tick + 15, age));
        boolean hero = wave < 2;
        int hand = wave % 2 == 0 ? -1 : 1;
        Rest rest = REST[wave];
        double size = (hero ? 2.42 : 1.58 + (wave % 3) * .11) * (paired ? .77 : 1);
        double sway = Math.sin(age * .066 + wave * 1.7);
        Vec3 branch = right.scale(hand), reveal = forward.scale(-1);
        double hanging = Math.max(rest.lift, Math.min(3.0, ground.y + 2.8 - root.y));
        Vec3 travel = reveal.scale(upper ? rest.reach * .77 : rest.reach)
                .add(branch.scale(rest.spread + (upper ? 2.6 : 0) + sway * .85))
                .add(0, hanging + (upper ? 5.0 : 0) + gather * 3.8 + snap * 2.8, 0);
        Vec3 shoulder = root.add(normal.scale(5.0)).add(branch.scale(.9)).add(0, upper ? 1.45 : 0, 0);
        Vec3 bend = root.add(reveal.scale(rest.reach * .65)).add(branch.scale(rest.bend + gather * 2.2))
                .add(0, rest.arch + (upper ? 3.2 : 0) + sway, 0);
        Vec3 wrist = root.add(travel).add(0, sway * .55, 0);
        Vec3 tangent = wrist.subtract(bend).normalize();
        Vec3 hookDirection = UP.add(branch.scale(rest.roll));
        Vec3 hookNormal = hookDirection.subtract(tangent.scale(hookDirection.dot(tangent))).normalize();
        Vec3 strikeAnchor = ground.add(branch.scale(4.5)).add(forward.scale(1.0));
        Vec3 strikeShoulder = shoulder.add(branch.scale(2.6));
        Vec3 strikeBend = ground.add(branch.scale(hero ? 10.8 : 12.5)).add(forward.scale(3.5)).add(0, 11.3 + wave % 3, 0);
        Vec3 follow = root.subtract(ground).multiply(1, 0, 1).normalize().scale(-.93);
        int sections = quality == 1 ? 19 : quality == 2 ? 25 : 34;
        double retract = smooth(197, 211, age);
        double extent = Math.max(.006, Math.min(emerge * 1.13, 1 - retract * .9));
        double curl = rest.curl + sway * .16 + gather * .86 + snap * .62;
        double wristAt = hero ? .73 : .66;
        for (int i = 0; i <= sections; i++) {
            double t = i * extent / sections;
            Vec3 coil;
            if (t < wristAt) {
                double u = t / wristAt;
                coil = bezier(root, shoulder, bend, wrist, u);
            } else {
                double p = (t - wristAt) / (1 - wristAt);
                double angle = p * curl, hook = (hero ? 3.65 : 2.74) * (1 - .44 * p);
                coil = wrist.add(tangent.scale(Math.sin(angle) * hook))
                        .add(hookNormal.scale((1 - Math.cos(angle)) * hook)).add(branch.scale(-p * 1.23));
            }
            if (cast > 0) {
                Vec3 drop = bezier(root, strikeShoulder, strikeBend, strikeAnchor, Math.min(1, t / .78));
                // Keep the wrist above the rock while the distal pads sweep through the impact mark.
                double run = Math.clamp((t - .70) / .30, 0, 1);
                double clearance = .015 + size * (.20 + .80 * Math.pow(1 - t, .86)) * .58
                        + Math.pow(1 - run, 3) * 1.8;
                Vec3 skid = ground.add(follow.scale((run - .58) * 6.5)).add(0, clearance, 0);
                drop = drop.lerp(skid, smooth(.69F, .88F, (float)t));
                float stretch = cast * smooth(0, .17F, (float)t);
                coil = coil.lerp(drop, stretch);
            }
            curve[i] = coil;
        }
        skin(mesh, sections, extent, size * Math.min(1, .40 + emerge), right, reveal, alpha, age, wave, quality, cast);
    }

    private static Vec3 bezier(Vec3 root, Vec3 shoulder, Vec3 bend, Vec3 tip, double t) {
        double u = 1 - t, a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, d = t * t * t;
        return new Vec3(root.x * a + shoulder.x * b + bend.x * c + tip.x * d,
                root.y * a + shoulder.y * b + bend.y * c + tip.y * d,
                root.z * a + shoulder.z * b + bend.z * c + tip.z * d);
    }

    private void skin(Mesh mesh, int sections, double extent, double size, Vec3 right, Vec3 reveal,
                      float alpha, float age, int wave, int quality, float cast) {
        AxisTable axes = quality == 1 ? LOW_SKIN : quality == 2 ? MEDIUM_SKIN : HIGH_SKIN;
        int sides = axes.ringA.length;
        Vec3 lateral = right;
        double oralRoll = 0;
        double roll = wave == 0 ? .62 : REST[wave].roll;
        Vec3 guide = reveal.scale((wave < 2 ? 1.65 : 1.14) * (1 - cast * .85))
                .add(right.scale(roll * (1 - cast))).add(0, -.48 - cast * 1.34, 0);
        for (int i = 0; i <= sections; i++) {
            Vec3 position = curve[i];
            Vec3 tangent = curve[Math.min(sections, i + 1)].subtract(curve[Math.max(0, i - 1)]).normalize();
            Vec3 stable = lateral.subtract(tangent.scale(lateral.dot(tangent))).normalize();
            if (stable.lengthSqr() < .1) stable = tangent.cross(UP).normalize();
            if (stable.lengthSqr() < .1) stable = tangent.cross(right).normalize();
            lateral = stable;
            // The pre-tapered wrist emerges first, with progressively broader arm feeding out behind it.
            double t = 1 - extent + i * extent / sections;
            Vec3 oral = guide.subtract(tangent.scale(guide.dot(tangent))).normalize();
            Vec3 rollSide = tangent.cross(stable);
            double advance = Math.atan2(oral.dot(stable), oral.dot(rollSide));
            if (i == 0) oralRoll = advance;
            else oralRoll += Math.clamp(Math.IEEEremainder(advance - oralRoll, TAU), -.23, .23);
            double twist = oralRoll + (.32 + .25 * Math.sin(age * .07 + wave)) * Math.sin(t * 6.0);
            oral = rollSide.scale(Math.cos(twist)).add(stable.scale(Math.sin(twist)));
            Vec3 broad = tangent.cross(oral).normalize();
            double cap = Math.clamp((1 - t) / .10, 0, 1);
            double radius = size * (.20 + .80 * Math.pow(Math.max(0, 1 - t), .86)) * Math.sqrt(cap * (2 - cap));
            radius *= 1 + .025 * Math.sin(t * 29 + wave) + .026 * Math.sin(t * 14 - age * .14);
            double[] ring = rings[i % 2], previous = rings[1 - i % 2];
            float[] shade = shades[i % 2], previousShade = shades[1 - i % 2];
            double broadLight = broad.dot(LIGHT), oralLight = oral.dot(LIGHT);
            for (int j = 0; j < sides; j++) {
                store(ring, j, position, broad, oral, axes.ringA[j] * radius, axes.ringB[j] * radius);
                double lambert = Math.max(0, broadLight * axes.normalA[j] + oralLight * axes.normalB[j]);
                double padLight = Math.max(0, axes.normalB[j] - .32) * .17;
                shade[j] = (float)Math.min(1, .64 + .28 * lambert + .08 * Math.pow(lambert, 7) + padLight);
            }
            if (i == 0) {
                for (int j = 0; j < sides; j++) {
                    mesh.tubePoint(position, tangent, 0x321125, alpha);
                    emit(mesh, ring, (j + 1) % sides, tangent, 0x321125, alpha);
                    emit(mesh, ring, j, tangent, 0x321125, alpha);
                    mesh.tubePoint(position, tangent, 0x321125, alpha);
                }
                continue;
            }
            float v = (float)(4.5 + t * 118) / 128;
            float previousV = (float)(4.5 + (t - extent / sections) * 118) / 128;
            for (int j = 0; j < sides; j++) {
                int next = (j + 1) % sides;
                double a = (axes.normalA[j] + axes.normalA[next]) * .5, b = (axes.normalB[j] + axes.normalB[next]) * .5;
                double nx = broad.x * a + oral.x * b, ny = broad.y * a + oral.y * b, nz = broad.z * a + oral.z * b;
                float u0 = (4.5F + j * 64F / sides) / 256, u1 = (4.5F + (j + 1) * 64F / sides) / 256;
                emit(mesh, previous, j, nx, ny, nz, u0, previousV, gray(previousShade[j]), alpha);
                emit(mesh, previous, next, nx, ny, nz, u1, previousV, gray(previousShade[next]), alpha);
                emit(mesh, ring, next, nx, ny, nz, u1, v, gray(shade[next]), alpha);
                emit(mesh, ring, j, nx, ny, nz, u0, v, gray(shade[j]), alpha);
            }
            if (i >= 2 && t > .13 && t < .94 && i < sections - 1) {
                int stepCups = quality == 1 ? 3 : 2;
                for (int row = 0; row < 2; row++) {
                    if ((i + row) % stepCups != 0) continue;
                    double shift = row == 0 ? -.39 : .39;
                    Vec3 foot = position.add(broad.scale(shift * radius)).add(oral.scale(radius * .52));
                    Vec3 cupNormal = oral.add(broad.scale(shift * .27)).normalize();
                    double spacing = Math.min(position.distanceTo(curve[i + 1]), position.distanceTo(curve[i - 1]));
                    double pad = .33 + .033 * Math.sin(i * 2.31 + row + wave);
                    sucker(mesh, foot, tangent, tangent.cross(cupNormal), cupNormal,
                            Math.min(radius * pad, spacing * .8), quality == 3 ? HIGH_CUP : LOW_CUP, i + row, alpha);
                }
            }
        }
    }

    private void sucker(Mesh mesh, Vec3 foot, Vec3 tangent, Vec3 broad, Vec3 normal, double radius,
                        CupRing shape, int seed, float alpha) {
        if (radius < .035) return;
        Vec3 lip = foot.add(normal.scale(radius * .36));
        Vec3 inner = foot.add(normal.scale(radius * .30));
        Vec3 cavity = foot.add(normal.scale(radius * .07));
        int sides = shape.x.length;
        for (int j = 0; j < sides; j++) {
            double grain = 1 + .045 * Math.sin(j * 3.2 + seed);
            double a = shape.x[j] * radius * grain, b = shape.y[j] * radius * (.91 + .06 * Math.sin(seed));
            store(cups[0], j, foot, broad, tangent, a * .89, b * .89);
            store(cups[1], j, lip, broad, tangent, a, b);
            store(cups[2], j, inner, broad, tangent, a * .54, b * .54);
        }
        int shade = gray(.75 + .23 * Math.max(0, normal.dot(LIGHT)));
        for (int j = 0; j < sides; j++) {
            int k = (j + 1) % sides;
            cupQuad(mesh, shape, cups[0], cups[1], j, k, 1.04, .89, normal, shade, alpha);
            cupQuad(mesh, shape, cups[1], cups[2], j, k, .89, .51, normal, shade, alpha);
            cupPoint(mesh, shape, cups[2], j, .51, normal, shade, alpha);
            cupPoint(mesh, shape, cups[2], k, .51, normal, shade, alpha);
            for (int p = 0; p < 2; p++)
                mesh.tubePoint(cavity.x, cavity.y, cavity.z, normal.x, normal.y, normal.z, 114.5F / 256, 42.5F / 128, shade, alpha);
        }
    }

    private static void cupQuad(Mesh mesh, CupRing shape, double[] first, double[] second, int j, int k,
                                double outer, double inner, Vec3 normal, int color, float alpha) {
        cupPoint(mesh, shape, first, j, outer, normal, color, alpha);
        cupPoint(mesh, shape, first, k, outer, normal, color, alpha);
        cupPoint(mesh, shape, second, k, inner, normal, color, alpha);
        cupPoint(mesh, shape, second, j, inner, normal, color, alpha);
    }

    private static void cupPoint(Mesh mesh, CupRing shape, double[] ring, int j, double size,
                                 Vec3 normal, int color, float alpha) {
        float u = (float)(114.5 + shape.x[j] * size * 31) / 256;
        float v = (float)(42.5 + shape.y[j] * size * 31) / 128;
        emit(mesh, ring, j, normal.x, normal.y, normal.z, u, v, color, alpha);
    }

    private static void store(double[] ring, int j, Vec3 position, Vec3 a, Vec3 b, double x, double y) {
        int p = j * 3;
        ring[p] = position.x + a.x * x + b.x * y;
        ring[p + 1] = position.y + a.y * x + b.y * y;
        ring[p + 2] = position.z + a.z * x + b.z * y;
    }

    private static void emit(Mesh mesh, double[] ring, int j, Vec3 normal, int color, float alpha) {
        int p = j * 3;
        mesh.tubePoint(ring[p], ring[p + 1], ring[p + 2], normal.x, normal.y, normal.z, color, alpha);
    }

    private static void emit(Mesh mesh, double[] ring, int j,
                             double nx, double ny, double nz, float u, float v, int color, float alpha) {
        int p = j * 3;
        mesh.tubePoint(ring[p], ring[p + 1], ring[p + 2], nx, ny, nz, u, v, color, alpha);
    }

    private static void quadTint(Mesh mesh, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal,
                                  int inside, int outside, float alpha) {
        mesh.tubePoint(a, normal, inside, alpha);
        mesh.tubePoint(b, normal, outside, alpha);
        mesh.tubePoint(c, normal, outside, alpha);
        mesh.tubePoint(d, normal, inside, alpha);
    }

    private static int gray(double value) { return (int)(value * 255) * 0x010101; }

    private static int mix(int a, int b, double t) {
        int red = (int)((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int green = (int)((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int blue = (int)((a & 255) * (1 - t) + (b & 255) * t);
        return red << 16 | green << 8 | blue;
    }
}
