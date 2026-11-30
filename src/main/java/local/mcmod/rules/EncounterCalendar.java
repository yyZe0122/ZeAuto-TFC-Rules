package local.mcmod.rules;

import dev.latvian.mods.kubejs.core.WithPersistentData;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.calendar.ICalendar;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class EncounterCalendar {
    public static final long DAY = ICalendar.CALENDAR_TICKS_IN_DAY;
    private static final String START = "mc_mod_calendar_start";
    private static final String ANNOUNCED = "mc_mod_announced_encounter_phase";

    static void start(ServerTickEvent.Pre event) {
        var server = event.getServer();
        var data = ((WithPersistentData)server).kjs$getPersistentData();
        if (!data.contains(START)) data.putLong(START, Calendars.SERVER.getCalendarTicks());
        if (server.getTickCount() % 20 != 0) return;

        int phase = phase(day(server.overworld()));
        if (!data.contains(ANNOUNCED)) {
            // The first observation establishes a baseline, including for established worlds.
            data.putInt(ANNOUNCED, phase);
        } else if (phase > data.getInt(ANNOUNCED) && server.getPlayerCount() > 0) {
            server.getPlayerList().broadcastSystemMessage(Component.translatable("mc_mod_rules.awakening." + phase), false);
            data.putInt(ANNOUNCED, phase);
        }
    }

    public static long ticks(ServerLevel level) {
        var data = ((WithPersistentData)level.getServer()).kjs$getPersistentData();
        return data.contains(START) ? Math.max(0, Calendars.SERVER.getCalendarTicks() - data.getLong(START)) : 0;
    }
    static long day(ServerLevel level) { return ticks(level) / DAY; }
    static int phase(long day) { return day < 90 ? 0 : day < 120 ? 1 : day < 180 ? 2 : 3; }
    static double siteChance(ServerLevel level) {
        return switch (phase(day(level))) {
            case 0 -> .01;
            case 1 -> .03;
            case 2 -> .06;
            default -> 1;
        };
    }
}
