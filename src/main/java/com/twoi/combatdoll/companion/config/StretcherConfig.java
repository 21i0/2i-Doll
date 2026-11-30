package com.twoi.combatdoll.companion.config;
import net.neoforged.neoforge.common.ModConfigSpec;
public final class StretcherConfig {
 private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
 private static final ModConfigSpec.BooleanValue INVITATION=B.comment("Allow 2i's private starfield invitation.").define("starfieldInvitation",true);
 private static final ModConfigSpec.BooleanValue TIME_STOP=B.comment("Allow 2i's rare companion time-stop interaction.").define("companionTimeStop",true);
 private static final ModConfigSpec.BooleanValue LEAF_DROP=B.comment("Standalone only: one lifetime leaf reward per player per world. With Stretcher installed its existing shared roll is used.").define("enableDollLeafDrop",true);
 private static final ModConfigSpec.DoubleValue LEAF_PROBABILITY=B.comment("Chance per broken leaf; 0.0001 is one in ten thousand.").defineInRange("dollLeafDropProbability",0.0001D,0D,1D);
 private static final ModConfigSpec.IntValue COMPANIONSHIP_INTERVAL=B.comment(
         "Active companionship seconds per +1 bond for the Combat Doll version of 2i. Uses server ticks; equipped or nearby owned dolls count, offline and stored dolls do not.")
         .defineInRange("companionshipSecondsPerBond",600,5,1200);
 private static final ModConfigSpec.IntValue ORDINARY_GIFT_COOLDOWN=B.comment(
         "Cooldown in seconds between ordinary gifts. Precious gifts bypass this cooldown and the daily ordinary gift allowance.")
         .defineInRange("ordinaryGiftCooldownSeconds",60,0,1200);
 private static final ModConfigSpec.IntValue ORDINARY_GIFT_BOND=B.comment(
         "Bond from a positive ordinary gift, including unlisted items and dragon eggs.")
         .defineInRange("ordinaryGiftBondPoints",1,1,10);
 private static final ModConfigSpec.IntValue PRECIOUS_GIFT_BOND=B.comment(
         "Bond from a precious gift, which bypasses the ordinary gift cooldown and daily allowance.")
         .defineInRange("preciousGiftBondPoints",2,1,10);
 public static final ModConfigSpec SPEC=B.build();
 public static boolean starfieldInvitationEnabled(){return INVITATION.get();}
 public static boolean serverTimeStop(){return TIME_STOP.get();}
 public static boolean enableDollLeafDrop(){return LEAF_DROP.get();}
 public static double dollLeafDropProbability(){return LEAF_PROBABILITY.get();}
 public static int companionshipTicksPerBond(){return COMPANIONSHIP_INTERVAL.get()*20;}
 public static int ordinaryGiftCooldownTicks(){return ORDINARY_GIFT_COOLDOWN.get()*20;}
 public static int ordinaryGiftBondPoints(){return ORDINARY_GIFT_BOND.get();}
 public static int preciousGiftBondPoints(){return PRECIOUS_GIFT_BOND.get();}
}
