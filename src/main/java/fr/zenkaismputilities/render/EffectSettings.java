package fr.zenkaismputilities.render;

import fr.zenkaismputilities.core.Section;

/** Auras, Kaioken, trails and ki weapons. */
public final class EffectSettings extends Section {
    public int kiWeaponView = 100;
    /** Aura trail in fast flight (TrailMixin): 0 none, 100 normal. */
    public int flightTrail = 100;
    /**
     * Auras (AuraView): stones and dust of the player's own aura, hidden for everyone (Traits); then that aura in first person, always or
     * only while flying.
     */
    public boolean hideAuraRocks, hideAuraDust, hideOwnAura, hideFlightAura;
    /** Player's Kaioken (KaiokenView), hidden for everyone (Traits): red skin and damage effect, then aura. */
    public boolean hideKaiokenTint, hideKaiokenAura;

    @Override
    public void sanitize() {
        kiWeaponView = clamp(kiWeaponView, 0, 100);
        flightTrail = clamp(flightTrail, 0, 100);
    }
}
