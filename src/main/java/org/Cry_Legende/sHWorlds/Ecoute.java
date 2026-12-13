package org.Cry_Legende.sHWorlds;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.event.world.WorldLoadEvent;

/**
 * Les mondes naissent avec le monde principal ; les règles se posent à chaque monde chargé ; le mode de jeu du monde est
 * donné à l'arrivée dans le monde et à la connexion.
 */
final class Ecoute implements Listener {

    private final SHWorlds plugin;

    Ecoute(SHWorlds plugin) {
        this.plugin = plugin;
    }

    /**
     * Le serveur ne crée un monde de plus qu'une fois le premier né : les mondes déclarés se chargent quand le monde
     * principal s'initialise, avant que les plugins chargés après les mondes ne démarrent.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void initialisation(WorldInitEvent evenement) {
        this.plugin.chargerAuDemarrage();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void charge(WorldLoadEvent evenement) {
        this.plugin.appliquerRegles(evenement.getWorld());
    }

    @EventHandler
    public void connexion(PlayerJoinEvent evenement) {
        imposerMode(evenement.getPlayer());
    }

    @EventHandler
    public void changementDeMonde(PlayerChangedWorldEvent evenement) {
        imposerMode(evenement.getPlayer());
    }

    /** Peut venir de plusieurs fils à la fois (mondes en parallèle) : ne lit que l'état, jamais modifié en place. */
    private void imposerMode(Player joueur) {
        Monde monde = this.plugin.etat().monde(joueur.getWorld().getName());
        if (monde == null) {
            return;
        }
        GameMode mode = monde.modeDeJeu();
        if (mode != null && joueur.getGameMode() != mode && !joueur.hasPermission("shworlds.bypass.modedejeu")) {
            joueur.setGameMode(mode);
        }
    }
}
