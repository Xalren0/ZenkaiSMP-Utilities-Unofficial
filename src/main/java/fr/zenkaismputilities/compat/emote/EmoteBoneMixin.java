package fr.zenkaismputilities.compat.emote;

import fr.zenkaismputilities.emote.EmotePose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

/** Gives the turn and the place of a bone to the emotes (EmotePose). */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.cache.object.GeoBone", remap = false)
public abstract class EmoteBoneMixin implements EmotePose.Bone {
    @Shadow public abstract float getRotX();

    @Shadow public abstract float getRotY();

    @Shadow public abstract float getRotZ();

    @Shadow public abstract float getPosX();

    @Shadow public abstract float getPosY();

    @Shadow public abstract float getPosZ();

    @Shadow public abstract void setRotX(float value);

    @Shadow public abstract void setRotY(float value);

    @Shadow public abstract void setRotZ(float value);

    @Shadow public abstract void setPosX(float value);

    @Shadow public abstract void setPosY(float value);

    @Shadow public abstract void setPosZ(float value);

    @Override
    public void zenkaismp$read(float[] turn, float[] move) {
        turn[0] = getRotX();
        turn[1] = getRotY();
        turn[2] = getRotZ();
        move[0] = getPosX();
        move[1] = getPosY();
        move[2] = getPosZ();
    }

    @Override
    public void zenkaismp$write(float[] turn, float[] move) {
        setRotX(turn[0]);
        setRotY(turn[1]);
        setRotZ(turn[2]);
        setPosX(move[0]);
        setPosY(move[1]);
        setPosZ(move[2]);
    }
}
