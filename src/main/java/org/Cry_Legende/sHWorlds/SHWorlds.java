package org.Cry_Legende.sHWorlds;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SHWorlds extends JavaPlugin {

    /** Ce que disent les fichiers : presets, mondes déclarés, fichiers refusés. Remplacé d'un bloc au rechargement. */
    record Etat(Map<String, Preset> presets, Map<String, Monde> mondes, Map<String, String> refus,
                Map<String, List<String>> avertissements) {

        Monde monde(String nom) {
            return this.mondes.get(nom.toLowerCase(Locale.ROOT));
        }

        Preset preset(String nom) {
            return this.presets.get(nom.toLowerCase(Locale.ROOT));
        }
    }

    private static final Pattern POSITION_YAML = Pattern.compile("line (\\d+), column (\\d+)");

    private volatile Etat etat = new Etat(Map.of(), Map.of(), Map.of(), Map.of());
    private volatile Textes textes;
    /** Vrai une fois les mondes du démarrage chargés (ou lancés au chargement à chaud). */
    private boolean demarrageFait;

    @Override
    public void onEnable() {
        declarerPermissions();
        YamlConfiguration config;
        YamlConfiguration messages;
        try {
            config = FichierConfig.charger(this, "config.yml", "presets");
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("config.yml invalide, presets du jar utilisés : " + e.getMessage());
            config = valeursDuJar("config.yml");
        }
        try {
            messages = FichierConfig.charger(this, "messages.yml");
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe("messages.yml invalide, textes du jar utilisés : " + e.getMessage());
            messages = valeursDuJar("messages.yml");
        }
        this.textes = new Textes(messages);
        Etat lu = lire(config, null);
        journaliser(lu);
        this.etat = lu;

        getServer().getPluginManager().registerEvents(new Ecoute(this), this);
        PluginCommand commande = getCommand("shworlds");
        if (commande != null) {
            Commandes commandes = new Commandes(this);
            commande.setExecutor(commandes);
            commande.setTabCompleter(commandes);
        }
        if (!getServer().getWorlds().isEmpty()) {
            // chargé pendant que le serveur tourne : les mondes existent déjà, ceux qui manquent se chargent maintenant
            for (World monde : getServer().getWorlds()) {
                appliquerRegles(monde);
            }
            chargerAuDemarrage();
        }
    }

    // ---- générateurs de bukkit.yml ----

    /**
     * {@code generator: SHWorlds:<preset>} dans bukkit.yml ; sans preset, celui du fichier du monde. Jamais null : un
     * preset inconnu donne le vide, pour que le monde principal ne se couvre pas de relief.
     */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String nomMonde, String id) {
        Etat e = this.etat;
        String nom = id == null || id.isBlank() ? null : id.trim();
        if (nom == null) {
            Monde monde = e.monde(nomMonde);
            nom = monde != null ? monde.preset() : Monde.PRESET_PAR_DEFAUT;
        }
        Preset preset = e.preset(nom);
        if (preset == null) {
            getLogger().severe("bukkit.yml, monde " + nomMonde + " : preset « " + nom + " » absent de config.yml,"
                    + " les chunks neufs seront vides");
            preset = Preset.VIDE_DE_SECOURS;
        }
        try {
            return Generateurs.pourBukkitYml(preset);
        } catch (IllegalArgumentException ex) {
            getLogger().severe("bukkit.yml, monde " + nomMonde + ", preset " + preset.nom() + " : " + ex.getMessage()
                    + ", les chunks neufs seront vides");
            return Generateurs.pourBukkitYml(Preset.VIDE_DE_SECOURS);
        }
    }

    // ---- chargement des mondes ----

    /**
     * Charge les mondes déclarés avec {@code charger: true} qui ne le sont pas encore. Une seule fois au démarrage :
     * appelé quand le monde principal naît, ou tout de suite si le plugin arrive serveur allumé.
     */
    void chargerAuDemarrage() {
        if (this.demarrageFait) {
            return;
        }
        this.demarrageFait = true;
        Etat e = this.etat;
        List<String> charges = new ArrayList<>();
        List<String> echecs = new ArrayList<>();
        for (Monde monde : e.mondes().values()) {
            if (!monde.charger() || Bukkit.getWorld(monde.nom()) != null) {
                continue;
            }
            try {
                charger(monde, e);
                charges.add(monde.nom());
            } catch (RuntimeException ex) {
                echecs.add(monde.nom() + " (" + raison(ex) + ")");
            }
        }
        for (Map.Entry<String, String> refus : e.refus().entrySet()) {
            echecs.add(refus.getKey() + " (" + refus.getValue() + ")");
        }
        getLogger().info("Mondes chargés (" + charges.size() + ") : "
                + (charges.isEmpty() ? "aucun" : String.join(", ", charges)));
        if (!echecs.isEmpty()) {
            getLogger().severe("Mondes NON chargés (" + echecs.size() + ") : " + String.join(" ; ", echecs));
        }
    }

    /**
     * Crée ou charge un monde déclaré. Sur le fil principal. Ses règles sont posées par {@link Ecoute} au moment où le
     * serveur annonce le monde chargé.
     *
     * @throws RuntimeException le monde n'a pas pu être chargé ; le message dit pourquoi
     */
    World charger(Monde monde, Etat e) {
        Preset preset = e.preset(monde.preset());
        if (preset == null) {
            throw new IllegalArgumentException("preset « " + monde.preset() + " » absent de config.yml");
        }
        ChunkGenerator generateur = Generateurs.pour(preset, monde.structures());
        WorldCreator createur = new WorldCreator(monde.nom())
                .environment(monde.environnement())
                .generateStructures(monde.structures());
        // le relief vanilla ne sert qu'aux presets vanilla ; pour les autres, le plus léger
        WorldType type = monde.type() != null ? monde.type()
                : preset.sorte() == Preset.Sorte.VANILLA ? WorldType.NORMAL : WorldType.FLAT;
        createur.type(type);
        if (monde.graine() != null) {
            createur.seed(monde.graine());
        }
        if (generateur != null) {
            createur.generator(generateur);
        }
        World cree = createur.createWorld();
        if (cree == null) {
            throw new IllegalStateException("le serveur n'a pas créé le monde");
        }
        return cree;
    }

    /** Pose les règles du fichier du monde, s'il en a un. Sur le fil principal. */
    void appliquerRegles(World monde) {
        Monde reglages = this.etat.monde(monde.getName());
        if (reglages == null) {
            return;
        }
        for (String faute : Regles.appliquer(monde, reglages)) {
            getLogger().warning("mondes/" + reglages.nom() + ".yml : " + faute + " (ignoré)");
        }
    }

    // ---- lecture des fichiers ----

    Path dossierMondes() {
        return getDataFolder().toPath().resolve("mondes");
    }

    /**
     * Lit les presets de {@code config} et les fichiers de mondes. {@code avant} (rechargement) : un fichier refusé
     * garde le monde tel qu'il était déclaré avant.
     */
    Etat lire(YamlConfiguration config, Etat avant) {
        Map<String, Preset> presets = new LinkedHashMap<>();
        Map<String, String> refus = new LinkedHashMap<>();
        ConfigurationSection section = config.getConfigurationSection("presets");
        if (section != null) {
            for (String nom : section.getKeys(false)) {
                ConfigurationSection s = section.getConfigurationSection(nom);
                try {
                    if (s == null) {
                        throw new IllegalArgumentException("une section avec type");
                    }
                    Preset preset = Preset.lire(nom, s);
                    if (preset.sorte() != Preset.Sorte.VANILLA) {
                        Generateurs.pour(preset, false); // biome et blocs connus du jeu
                    }
                    presets.put(nom.toLowerCase(Locale.ROOT), preset);
                } catch (IllegalArgumentException ex) {
                    refus.put("config.yml presets." + nom, ex.getMessage());
                }
            }
        }

        Map<String, Monde> mondes = new LinkedHashMap<>();
        Map<String, List<String>> avertissements = new LinkedHashMap<>();
        Path dossier = dossierMondes();
        try {
            Files.createDirectories(dossier);
        } catch (IOException ex) {
            refus.put("mondes/", "dossier impossible à créer (" + ex.getMessage() + ")");
        }
        List<Path> fichiers = new ArrayList<>();
        try (Stream<Path> flux = Files.list(dossier)) {
            flux.filter(p -> p.getFileName().toString().endsWith(".yml") && Files.isRegularFile(p))
                    .sorted()
                    .forEach(fichiers::add);
        } catch (IOException ex) {
            refus.put("mondes/", "dossier illisible (" + ex.getMessage() + ")");
        }
        for (Path fichier : fichiers) {
            String nomFichier = fichier.getFileName().toString();
            String nom = nomFichier.substring(0, nomFichier.length() - 4);
            String cle = nom.toLowerCase(Locale.ROOT);
            String etiquette = "mondes/" + nomFichier;
            if (mondes.containsKey(cle)) {
                refus.put(etiquette, "même monde que mondes/" + mondes.get(cle).nom() + ".yml");
                continue;
            }
            try {
                if (!nom.matches("[A-Za-z0-9_.-]+")) {
                    throw new IllegalArgumentException("nom de monde : lettres, chiffres, _ . - seulement");
                }
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.loadFromString(Files.readString(fichier, StandardCharsets.UTF_8));
                Monde monde = Monde.lire(nom, yaml);
                if (!presets.containsKey(monde.preset().toLowerCase(Locale.ROOT))) {
                    throw new IllegalArgumentException("preset « " + monde.preset() + " » absent de config.yml");
                }
                mondes.put(cle, monde);
                if (!monde.avertissements().isEmpty()) {
                    avertissements.put(etiquette, monde.avertissements());
                }
            } catch (IOException | InvalidConfigurationException | IllegalArgumentException ex) {
                refus.put(etiquette, raison(ex));
                Monde ancien = avant == null ? null : avant.monde(nom);
                if (ancien != null) {
                    mondes.put(cle, ancien);
                }
            }
        }
        return new Etat(Map.copyOf(presets), Collections.unmodifiableMap(mondes), Map.copyOf(refus),
                Map.copyOf(avertissements));
    }

    /** Écrit dans la console les fichiers refusés et les valeurs ignorées. */
    void journaliser(Etat e) {
        for (Map.Entry<String, String> refus : e.refus().entrySet()) {
            getLogger().severe(refus.getKey() + " refusé : " + refus.getValue());
        }
        for (Map.Entry<String, List<String>> avert : e.avertissements().entrySet()) {
            for (String faute : avert.getValue()) {
                getLogger().warning(avert.getKey() + " : " + faute + " (ignoré)");
            }
        }
    }

    /** Vrai pour le monde principal (level-name), que le serveur crée lui-même. */
    static boolean estPrincipal(String nom) {
        List<World> mondes = Bukkit.getWorlds();
        return !mondes.isEmpty() && mondes.getFirst().getName().equalsIgnoreCase(nom);
    }

    /** Le message d'une erreur sur une ligne ; une faute de YAML se résume à sa position et à ce qui était attendu. */
    static String raison(Throwable e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            return e.getClass().getSimpleName();
        }
        if (!message.contains("\n")) {
            return message;
        }
        String position = null;
        StringBuilder quoi = new StringBuilder();
        for (String ligne : message.split("\\R")) {
            String l = ligne.strip();
            Matcher m = POSITION_YAML.matcher(l);
            if (l.startsWith("in ") && m.find()) {
                position = "ligne " + m.group(1) + ", colonne " + m.group(2);
            } else if (!l.isEmpty() && !ligne.startsWith(" ") && !l.equals("^")) {
                quoi.append(quoi.isEmpty() ? "" : " ").append(l);
            }
        }
        return (position != null ? position + " : " : "") + quoi;
    }

    // ---- accès ----

    Etat etat() {
        return this.etat;
    }

    void etat(Etat nouveau) {
        this.etat = nouveau;
    }

    Textes textes() {
        return this.textes;
    }

    void textes(Textes nouveaux) {
        this.textes = nouveaux;
    }

    /** Un premier chargement à chaud n'enregistre pas les permissions de plugin.yml : elles le sont ici quand il en manque. */
    private void declarerPermissions() {
        PluginManager gestion = getServer().getPluginManager();
        for (Permission permission : getPluginMeta().getPermissions()) {
            if (gestion.getPermission(permission.getName()) == null) {
                gestion.addPermission(permission);
            }
        }
    }

    YamlConfiguration valeursDuJar(String nom) {
        YamlConfiguration valeurs = new YamlConfiguration();
        try (var flux = getResource(nom)) {
            if (flux != null) {
                valeurs.loadFromString(new String(flux.readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().severe(nom + " du jar illisible : " + e.getMessage());
        }
        return valeurs;
    }
}
