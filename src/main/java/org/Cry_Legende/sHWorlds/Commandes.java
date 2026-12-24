package org.Cry_Legende.sHWorlds;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.generator.ChunkGenerator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** /shworlds : list, info, tp, load, reload. La console peut tout utiliser. */
final class Commandes implements TabExecutor {

    private static final List<String> SOUS_COMMANDES = List.of("list", "info", "tp", "load", "reload");

    private final SHWorlds plugin;

    Commandes(SHWorlds plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender expediteur, Command commande, String alias, String[] args) {
        Textes t = this.plugin.textes();
        String sous = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean avecMonde = sous.equals("info") || sous.equals("tp") || sous.equals("load");
        if (!SOUS_COMMANDES.contains(sous) || (avecMonde && args.length < 2)) {
            List<String> permises = SOUS_COMMANDES.stream()
                    .filter(s -> expediteur.hasPermission("shworlds.admin." + s))
                    .toList();
            if (permises.isEmpty()) {
                t.envoyer(expediteur, "commande.permission");
            } else {
                String liste = permises.size() == 1 ? permises.getFirst() : "<" + String.join("|", permises) + ">";
                boolean monde = permises.stream().anyMatch(s -> s.equals("info") || s.equals("tp") || s.equals("load"));
                t.envoyer(expediteur, "commande.usage", "{liste}", liste + (monde ? " [monde]" : ""));
            }
            return true;
        }
        if (!expediteur.hasPermission("shworlds.admin." + sous)) {
            t.envoyer(expediteur, "commande.permission");
            return true;
        }
        switch (sous) {
            case "list" -> lister(expediteur);
            case "info" -> info(expediteur, args[1]);
            case "tp" -> teleporter(expediteur, args[1], args.length > 2 ? args[2] : null);
            case "load" -> charger(expediteur, args[1]);
            default -> recharger(expediteur);
        }
        return true;
    }

    // ---- list ----

    private void lister(CommandSender expediteur) {
        Textes t = this.plugin.textes();
        SHWorlds.Etat e = this.plugin.etat();
        List<World> charges = Bukkit.getWorlds();
        List<Monde> absents = e.mondes().values().stream().filter(m -> Bukkit.getWorld(m.nom()) == null).toList();
        t.envoyer(expediteur, "liste.titre", "{nombre}", String.valueOf(charges.size() + absents.size()));
        for (World monde : charges) {
            t.envoyer(expediteur, "liste.charge", "{monde}", monde.getName(), "{preset}", preset(e, monde),
                    "{joueurs}", String.valueOf(monde.getPlayerCount()),
                    "{chunks}", String.valueOf(monde.getChunkCount()));
        }
        for (Monde monde : absents) {
            t.envoyer(expediteur, "liste.non-charge", "{monde}", monde.nom(), "{preset}", monde.preset());
        }
    }

    /**
     * Le générateur d'un monde chargé : son preset quand SHWorlds l'a créé ; pour le monde principal et les mondes
     * d'autres plugins, ce qui génère vraiment ses chunks (bukkit.yml, le jeu ou le plugin).
     */
    private String preset(SHWorlds.Etat e, World charge) {
        Monde monde = e.monde(charge.getName());
        if (monde != null && !SHWorlds.estPrincipal(charge.getName())) {
            return monde.preset();
        }
        ChunkGenerator generateur = charge.getGenerator();
        if (generateur instanceof Generateurs.DePreset sien) {
            return sien.preset();
        }
        return generateur == null ? this.plugin.textes().brut("mots.jeu") : generateur.getClass().getSimpleName();
    }

    // ---- info ----

    private void info(CommandSender expediteur, String nom) {
        Textes t = this.plugin.textes();
        SHWorlds.Etat e = this.plugin.etat();
        World charge = Bukkit.getWorld(nom);
        Monde monde = e.monde(nom);
        if (charge == null && monde == null) {
            t.envoyer(expediteur, "commande.monde-inconnu", "{monde}", nom);
            return;
        }
        String vraiNom = charge != null ? charge.getName() : monde.nom();
        String nonRegle = t.brut("mots.non-regle");
        t.envoyer(expediteur, "info.titre", "{monde}", vraiNom);
        t.envoyer(expediteur, "info.fichier", "{fichier}", monde != null
                ? "plugins/SHWorlds/mondes/" + monde.nom() + ".yml" : t.brut("mots.sans-fichier"));
        t.envoyer(expediteur, "info.dossier", "{dossier}", dossier(charge, vraiNom));
        String graine = charge != null ? String.valueOf(charge.getSeed())
                : monde.graine() != null ? String.valueOf(monde.graine()) : t.brut("mots.hasard");
        t.envoyer(expediteur, "info.generation", "{preset}", charge != null ? preset(e, charge) : monde.preset(),
                "{environnement}", String.valueOf(charge != null ? charge.getEnvironment() : monde.environnement()),
                "{graine}", graine);
        if (charge != null) {
            t.envoyer(expediteur, "info.charge", "{joueurs}", String.valueOf(charge.getPlayerCount()),
                    "{chunks}", String.valueOf(charge.getChunkCount()),
                    "{entites}", String.valueOf(charge.getEntityCount()));
            t.envoyer(expediteur, "info.regles", "{difficulte}", charge.getDifficulty().name(),
                    "{pvp}", t.ouiNon(Boolean.TRUE.equals(charge.getGameRuleValue(GameRules.PVP))),
                    "{apparitions}", t.ouiNon(Boolean.TRUE.equals(charge.getGameRuleValue(GameRules.SPAWN_MOBS))),
                    "{monstres}", t.ouiNon(Boolean.TRUE.equals(charge.getGameRuleValue(GameRules.SPAWN_MONSTERS))));
            Location point = charge.getSpawnLocation();
            t.envoyer(expediteur, "info.apparition", "{x}", arrondi(point.getX()), "{y}", arrondi(point.getY()),
                    "{z}", arrondi(point.getZ()));
        } else {
            t.envoyer(expediteur, "info.non-charge");
            Monde.Apparitions apparitions = monde.apparitions();
            t.envoyer(expediteur, "info.regles",
                    "{difficulte}", monde.difficulte() != null ? monde.difficulte().name() : nonRegle,
                    "{pvp}", monde.pvp() != null ? t.ouiNon(monde.pvp()) : nonRegle,
                    "{apparitions}", apparitions != null
                            ? t.ouiNon(apparitions.monstres() || apparitions.animaux()) : nonRegle,
                    "{monstres}", apparitions != null ? t.ouiNon(apparitions.monstres()) : nonRegle);
            if (monde.apparition() != null) {
                t.envoyer(expediteur, "info.apparition", "{x}", arrondi(monde.apparition().x()),
                        "{y}", arrondi(monde.apparition().y()), "{z}", arrondi(monde.apparition().z()));
            }
        }
        if (monde != null && monde.modeDeJeu() != null) {
            t.envoyer(expediteur, "info.mode-de-jeu", "{mode}", monde.modeDeJeu().name());
        }
    }

    private static String dossier(World charge, String nom) {
        Path racine = Bukkit.getWorldContainer().toPath().toAbsolutePath().normalize();
        Path dossier;
        if (charge != null) {
            dossier = charge.getWorldFolder().toPath().toAbsolutePath().normalize();
        } else {
            List<World> mondes = Bukkit.getWorlds();
            String niveau = mondes.isEmpty() ? "world" : mondes.getFirst().getName();
            dossier = racine.resolve(niveau).resolve("dimensions").resolve("minecraft")
                    .resolve(nom.toLowerCase(Locale.ROOT));
        }
        return dossier.startsWith(racine) ? racine.relativize(dossier).toString().replace('\\', '/') : dossier.toString();
    }

    private static String arrondi(double valeur) {
        return valeur == Math.rint(valeur) ? String.valueOf((long) valeur) : String.format(Locale.ROOT, "%.1f", valeur);
    }

    // ---- tp ----

    private void teleporter(CommandSender expediteur, String nom, String nomJoueur) {
        Textes t = this.plugin.textes();
        World monde = Bukkit.getWorld(nom);
        if (monde == null) {
            if (this.plugin.etat().monde(nom) != null) {
                t.envoyer(expediteur, "tp.non-charge", "{monde}", this.plugin.etat().monde(nom).nom());
            } else {
                t.envoyer(expediteur, "commande.monde-inconnu", "{monde}", nom);
            }
            return;
        }
        Player joueur;
        if (nomJoueur != null) {
            joueur = Bukkit.getPlayerExact(nomJoueur);
            if (joueur == null) {
                t.envoyer(expediteur, "commande.joueur-inconnu", "{joueur}", nomJoueur);
                return;
            }
        } else if (expediteur instanceof Player soi) {
            joueur = soi;
        } else {
            t.envoyer(expediteur, "commande.console-joueur");
            return;
        }
        String nomMonde = monde.getName();
        Location point = monde.getSpawnLocation();
        if (point.getX() == Math.floor(point.getX()) && point.getZ() == Math.floor(point.getZ())) {
            point.add(0.5, 0, 0.5); // le point d'apparition est un bloc : au milieu
        }
        joueur.teleportAsync(point, PlayerTeleportEvent.TeleportCause.COMMAND).thenAccept(fait -> {
            if (!fait) {
                t.envoyer(expediteur, "tp.echec", "{monde}", nomMonde);
            } else if (joueur.equals(expediteur)) {
                t.envoyer(expediteur, "tp.fait", "{monde}", nomMonde);
            } else {
                t.envoyer(expediteur, "tp.autre", "{joueur}", joueur.getName(), "{monde}", nomMonde);
            }
        });
    }

    // ---- load ----

    private void charger(CommandSender expediteur, String nom) {
        Textes t = this.plugin.textes();
        SHWorlds.Etat e = this.plugin.etat();
        World charge = Bukkit.getWorld(nom);
        if (charge != null) {
            t.envoyer(expediteur, "chargement.deja", "{monde}", charge.getName());
            return;
        }
        Monde monde = e.monde(nom);
        if (monde == null) {
            t.envoyer(expediteur, "chargement.non-declare", "{monde}", nom);
            return;
        }
        long debut = System.nanoTime();
        try {
            this.plugin.charger(monde, e);
            t.envoyer(expediteur, "chargement.fait", "{monde}", monde.nom(),
                    "{ms}", String.valueOf((System.nanoTime() - debut) / 1_000_000));
        } catch (RuntimeException ex) {
            this.plugin.getLogger().warning("Chargement de " + monde.nom() + " refusé : " + SHWorlds.raison(ex));
            t.envoyer(expediteur, "chargement.echec", "{monde}", monde.nom(), "{erreur}", SHWorlds.raison(ex));
        }
    }

    // ---- reload ----

    private void recharger(CommandSender expediteur) {
        String fichier = "config.yml";
        YamlConfiguration config;
        YamlConfiguration messages;
        try {
            config = FichierConfig.charger(this.plugin, "config.yml", "presets");
            fichier = "messages.yml";
            messages = FichierConfig.charger(this.plugin, "messages.yml");
        } catch (IOException | InvalidConfigurationException ex) {
            this.plugin.textes().envoyer(expediteur, "rechargement.erreur", "{fichier}", fichier,
                    "{erreur}", SHWorlds.raison(ex));
            return;
        }
        Textes t = new Textes(messages);
        this.plugin.textes(t);
        SHWorlds.Etat avant = this.plugin.etat();
        SHWorlds.Etat apres = this.plugin.lire(config, avant);
        this.plugin.journaliser(apres);

        List<String> redemarrage = new ArrayList<>();
        List<String> retires = new ArrayList<>();
        for (World monde : Bukkit.getWorlds()) {
            Monde ancien = avant.monde(monde.getName());
            Monde nouveau = apres.monde(monde.getName());
            if (ancien != null && nouveau == null) {
                retires.add(monde.getName());
            } else if (nouveau != null && !SHWorlds.estPrincipal(monde.getName())
                    && (ancien == null || !ancien.generation().equals(nouveau.generation()))) {
                redemarrage.add(monde.getName());
            }
        }
        this.plugin.etat(apres);
        for (World monde : Bukkit.getWorlds()) {
            this.plugin.appliquerRegles(monde);
        }
        Set<String> charges = new LinkedHashSet<>();
        for (Monde monde : apres.mondes().values()) {
            if (!monde.charger() || Bukkit.getWorld(monde.nom()) != null) {
                continue;
            }
            try {
                this.plugin.charger(monde, apres);
                charges.add(monde.nom());
            } catch (RuntimeException ex) {
                this.plugin.getLogger().warning("Chargement de " + monde.nom() + " refusé : " + SHWorlds.raison(ex));
                t.envoyer(expediteur, "chargement.echec", "{monde}", monde.nom(), "{erreur}", SHWorlds.raison(ex));
            }
        }
        for (Map.Entry<String, String> refus : apres.refus().entrySet()) {
            t.envoyer(expediteur, "rechargement.refuse", "{fichier}", refus.getKey(), "{erreur}", refus.getValue());
        }
        for (Map.Entry<String, List<String>> avert : apres.avertissements().entrySet()) {
            for (String faute : avert.getValue()) {
                t.envoyer(expediteur, "rechargement.ignore", "{fichier}", avert.getKey(), "{erreur}", faute);
            }
        }
        t.envoyer(expediteur, "rechargement.fait", "{mondes}", String.valueOf(apres.mondes().size()));
        if (!charges.isEmpty()) {
            t.envoyer(expediteur, "rechargement.charges", "{mondes}", String.join(", ", charges));
        }
        if (!redemarrage.isEmpty()) {
            t.envoyer(expediteur, "rechargement.redemarrage", "{mondes}", String.join(", ", redemarrage));
        }
        if (!retires.isEmpty()) {
            t.envoyer(expediteur, "rechargement.retires", "{mondes}", String.join(", ", retires));
        }
    }

    // ---- complétion ----

    @Override
    public List<String> onTabComplete(CommandSender expediteur, Command commande, String alias, String[] args) {
        List<String> propositions = new ArrayList<>();
        if (args.length == 1) {
            String debut = args[0].toLowerCase(Locale.ROOT);
            for (String sous : SOUS_COMMANDES) {
                if (sous.startsWith(debut) && expediteur.hasPermission("shworlds.admin." + sous)) {
                    propositions.add(sous);
                }
            }
            return propositions;
        }
        String sous = args[0].toLowerCase(Locale.ROOT);
        if (!expediteur.hasPermission("shworlds.admin." + sous)) {
            return propositions;
        }
        if (args.length == 2 && (sous.equals("info") || sous.equals("tp") || sous.equals("load"))) {
            String debut = args[1].toLowerCase(Locale.ROOT);
            Set<String> noms = new LinkedHashSet<>();
            if (!sous.equals("load")) {
                Bukkit.getWorlds().forEach(m -> noms.add(m.getName()));
            }
            for (Monde monde : this.plugin.etat().mondes().values()) {
                boolean charge = Bukkit.getWorld(monde.nom()) != null;
                if (sous.equals("info") || (sous.equals("load") && !charge)) {
                    noms.add(monde.nom());
                }
            }
            for (String nom : noms) {
                if (nom.toLowerCase(Locale.ROOT).startsWith(debut)) {
                    propositions.add(nom);
                }
            }
        } else if (args.length == 3 && sous.equals("tp")) {
            String debut = args[2].toLowerCase(Locale.ROOT);
            for (Player joueur : Bukkit.getOnlinePlayers()) {
                if (joueur.getName().toLowerCase(Locale.ROOT).startsWith(debut)) {
                    propositions.add(joueur.getName());
                }
            }
        }
        return propositions;
    }
}
