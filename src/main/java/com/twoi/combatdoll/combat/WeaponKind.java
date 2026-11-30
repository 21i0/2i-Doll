package com.twoi.combatdoll.combat;
public enum WeaponKind {
    // IDs are saved in packets/replays; append kinds without renumbering old ones.
    BOOK, STAFF, AXOLOTL, SWORD;
    public static WeaponKind decode(int id) { return id==3?SWORD:id==2?AXOLOTL:id==1?STAFF:BOOK; }
}
