package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.integration.Integration;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SableIntegration implements Integration {
    @Override
    public void register(TbLog log) {
        try {
            AbilityHooks.seats(new SableSeats());
        } catch (ReflectiveOperationException e) {
            log.warn("Aeronautics ship seats are unavailable: " + e);
        }
        try {
            ShipFrames.install(new SableShipFrames());
            ShipPilots pilots = new ShipPilots(ModList.get().isLoaded("simulated") ? ShipControls::find : null);
            AbilityHooks.ships(pilots);
            VoyageRunner voyages = new VoyageRunner(pilots);
            Fleets fleets = new Fleets(pilots, ship -> pilots.captained(ship) || voyages.steering(ship));
            Moorings moorings = new Moorings(ship -> pilots.flying(ship) || voyages.steering(ship) || fleets.following(ship));
            pilots.moorings(moorings);
            AutoAssembly liftOff = new AutoAssembly(moorings);
            Overboard overboard = new Overboard();
            NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
                pilots.tick(event.getServer());
                voyages.tick(event.getServer());
                fleets.tick(event.getServer());
                moorings.tick(event.getServer());
                liftOff.tick(event.getServer());
                overboard.tick(event.getServer());
            });
            NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
                voyages.clear();
                fleets.clear();
                moorings.clear();
            });
        } catch (LinkageError e) {
            log.warn("Aeronautics ship pilots are unavailable: " + e);
        }
    }
}
