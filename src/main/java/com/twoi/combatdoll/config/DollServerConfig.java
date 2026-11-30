package com.twoi.combatdoll.config;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class DollServerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue LEAF_CHANCE;
    public static final ModConfigSpec.BooleanValue SWORD_TERRAIN_DAMAGE;
    public static final ModConfigSpec.DoubleValue SWORD_EXPLOSION_POWER;
    static {
        var b=new ModConfigSpec.Builder();
        LEAF_CHANCE=b.comment("Standalone 2i leaf reward chance, once per player per save. Disabled automatically when Useless Stretcher supplies its existing 2i reward.")
                .defineInRange("two_i_leaf_chance",.0001,0,1);
        SWORD_TERRAIN_DAMAGE=b.comment("Allow the piston sword's single TNT-style impact to break terrain. Also requires mobGriefing and honors normal explosion/protection events.")
                .define("piston_sword_terrain_damage",true);
        SWORD_EXPLOSION_POWER=b.comment("Single bounded impact radius; TNT is 4. No fire or repeated explosion.")
                .defineInRange("piston_sword_explosion_power",4.0,0,6);
        SPEC=b.build();
    }
}
