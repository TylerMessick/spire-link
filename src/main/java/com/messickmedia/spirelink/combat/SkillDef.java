package com.messickmedia.spirelink.combat;

/**
 * A sword skill. charge = ticks the blade gathers light before it fires; cooldown and post (the freeze after the last hit)
 * are in ticks; hits/power are shown in the menu.
 */
public record SkillDef(String id, WeaponClass cls, int level, int charge, int cooldown, int post, int hits, float power, int color) {}
