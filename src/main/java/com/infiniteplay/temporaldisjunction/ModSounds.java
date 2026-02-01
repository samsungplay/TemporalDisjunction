package com.infiniteplay.temporaldisjunction;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public class ModSounds {
    
    public static final Identifier registerSound = Identifier.of("temporaldisjunction:register");
    public static SoundEvent REGISTER_SOUND = SoundEvent.of(registerSound);

    public static final Identifier errorSound = Identifier.of("temporaldisjunction:error");
    public static SoundEvent ERROR_SOUND = SoundEvent.of(errorSound);
    public static final Identifier linkSound = Identifier.of("temporaldisjunction:link_region");
    public static SoundEvent LINK_SOUND = SoundEvent.of(linkSound);
    public static final Identifier cornerSound = Identifier.of("temporaldisjunction:corner_register");
    public static SoundEvent CORNER_SOUND = SoundEvent.of(cornerSound);
    public static final Identifier timeManipulationSound = Identifier.of("temporaldisjunction:time_manipulation");
    public static SoundEvent TIME_MANIPULATION_SOUND = SoundEvent.of(timeManipulationSound);
    public static final Identifier clockSound = Identifier.of("temporaldisjunction:clock");
    public static final SoundEvent CLOCK_SOUND = SoundEvent.of(clockSound);

    public static final Identifier activateSound = Identifier.of("temporaldisjunction:activate_time_stone");

    public static final SoundEvent ACTIVATE_TIME_STONE = SoundEvent.of(activateSound);

    public static final Identifier realityStoneSound = Identifier.of("temporaldisjunction:reality_stone_activate");

    public static final SoundEvent ACTIVATE_REALITY_STONE = SoundEvent.of(realityStoneSound);


    public static void initialize() {
        Registry.register(Registries.SOUND_EVENT,errorSound,ERROR_SOUND);
        Registry.register(Registries.SOUND_EVENT,linkSound,LINK_SOUND);
        Registry.register(Registries.SOUND_EVENT,registerSound,REGISTER_SOUND);
        Registry.register(Registries.SOUND_EVENT,cornerSound,CORNER_SOUND);
        Registry.register(Registries.SOUND_EVENT,timeManipulationSound,TIME_MANIPULATION_SOUND);
        Registry.register(Registries.SOUND_EVENT,clockSound,CLOCK_SOUND);
        Registry.register(Registries.SOUND_EVENT,activateSound,ACTIVATE_TIME_STONE);
        Registry.register(Registries.SOUND_EVENT,realityStoneSound,ACTIVATE_REALITY_STONE);
    }

}
