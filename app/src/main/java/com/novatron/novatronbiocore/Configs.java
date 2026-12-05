package com.novatron.novatronbiocore;

import java.util.Random;

public final class Configs{

    public static final float UI_SCALE_SMALL   = 0.6f;
    public static final float UI_SCALE_DEFAULT = 1.0f;
    public static final float UI_SCALE_BIG     = 1.2f;

    public static float UI_SCALE = UI_SCALE_DEFAULT;

    public static boolean IS_USE_FLOATING_VIEWS = false;
    public static boolean USE_VIBRATION = true;
    public static boolean DEBUG = false;

    public static boolean USE_SOUND_EFFECT = true;
    public static boolean USE_MUSIC = true;

    public static float nextFloat(Random r, float bound){
        return r.nextFloat() * bound;
    }

    public static float nextFloat(Random r, float min, float max){
        return r.nextFloat() * (max - min) + min;
    }
}
