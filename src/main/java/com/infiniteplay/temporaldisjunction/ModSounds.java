package com.infiniteplay.temporaldisjunction;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.Identifier;

public class ModSounds {
    
    public static final Identifier registerSound = Identifier.parse("temporaldisjunction:register");
    public static SoundEvent REGISTER_SOUND = SoundEvent.createVariableRangeEvent(registerSound);

    public static final Identifier errorSound = Identifier.parse("temporaldisjunction:error");
    public static SoundEvent ERROR_SOUND = SoundEvent.createVariableRangeEvent(errorSound);
    public static final Identifier linkSound = Identifier.parse("temporaldisjunction:link_region");
    public static SoundEvent LINK_SOUND = SoundEvent.createVariableRangeEvent(linkSound);
    public static final Identifier cornerSound = Identifier.parse("temporaldisjunction:corner_register");
    public static SoundEvent CORNER_SOUND = SoundEvent.createVariableRangeEvent(cornerSound);
    public static final Identifier timeManipulationSound = Identifier.parse("temporaldisjunction:time_manipulation");
    public static SoundEvent TIME_MANIPULATION_SOUND = SoundEvent.createVariableRangeEvent(timeManipulationSound);
    public static final Identifier clockSound = Identifier.parse("temporaldisjunction:clock");
    public static final SoundEvent CLOCK_SOUND = SoundEvent.createVariableRangeEvent(clockSound);

    public static final Identifier activateSound = Identifier.parse("temporaldisjunction:activate_time_stone");

    public static final SoundEvent ACTIVATE_TIME_STONE = SoundEvent.createVariableRangeEvent(activateSound);

    public static final Identifier realityStoneSound = Identifier.parse("temporaldisjunction:reality_stone_activate");

    public static final SoundEvent ACTIVATE_REALITY_STONE = SoundEvent.createVariableRangeEvent(realityStoneSound);


    public static void initialize() {
        Registry.register(BuiltInRegistries.SOUND_EVENT,errorSound,ERROR_SOUND);
        Registry.register(BuiltInRegistries.SOUND_EVENT,linkSound,LINK_SOUND);
        Registry.register(BuiltInRegistries.SOUND_EVENT,registerSound,REGISTER_SOUND);
        Registry.register(BuiltInRegistries.SOUND_EVENT,cornerSound,CORNER_SOUND);
        Registry.register(BuiltInRegistries.SOUND_EVENT,timeManipulationSound,TIME_MANIPULATION_SOUND);
        Registry.register(BuiltInRegistries.SOUND_EVENT,clockSound,CLOCK_SOUND);
        Registry.register(BuiltInRegistries.SOUND_EVENT,activateSound,ACTIVATE_TIME_STONE);
        Registry.register(BuiltInRegistries.SOUND_EVENT,realityStoneSound,ACTIVATE_REALITY_STONE);
    }

}
