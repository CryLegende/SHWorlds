package org.Cry_Legende.sHWorlds;

import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Un monde déclaré par son fichier {@code mondes/<nom>.yml}. Une valeur null est une option absente : le monde garde ce
 * qu'il a enregistré.
 *
 * @param avertissements options inconnues et valeurs de règles fausses, ignorées (le monde se charge sans elles)
 */
record Monde(String nom, String preset, World.Environment environnement, WorldType type, Long graine,
             boolean structures, boolean charger, Difficulty difficulte, Boolean pvp, Apparitions apparitions,
             Map<String, String> regles, GameMode modeDeJeu, Point apparition, List<String> avertissements) {

    /** Les deux interrupteurs d'apparition naturelle (une clé absente de la section vaut true). */
    record Apparitions(boolean monstres, boolean animaux) {
    }

    record Point(double x, double y, double z, float yaw, float pitch) {
    }

    static final String PRESET_PAR_DEFAUT = "vide";

    /** Les options d'un fichier de monde ; les clés de « regles » sont celles du jeu, contrôlées quand elles sont posées. */
    private static final Set<String> OPTIONS = Set.of("preset", "environnement", "type", "graine", "structures", "charger",
            "difficulte", "pvp", "apparitions", "apparitions.monstres", "apparitions.animaux", "regles", "mode-de-jeu",
            "point-d-apparition", "point-d-apparition.x", "point-d-apparition.y", "point-d-apparition.z",
            "point-d-apparition.yaw", "point-d-apparition.pitch");

    /**
     * Lit le fichier d'un monde. Une valeur fausse de génération (preset, environnement, type, graine, structures,
     * charger) refuse tout le monde : mieux vaut un monde absent, que le démarrage signale, que des chunks neufs générés
     * autrement pour toujours. Une valeur fausse de règle est seulement ignorée.
     *
     * @throws IllegalArgumentException valeur de génération fausse ; le message dit laquelle
     */
    static Monde lire(String nom, YamlConfiguration fichier) {
        String preset = fichier.getString("preset", PRESET_PAR_DEFAUT).trim();
        if (preset.isEmpty()) {
            throw new IllegalArgumentException("preset vide");
        }
        World.Environment environnement = valeur(fichier, "environnement", World.Environment.class,
                World.Environment.NORMAL, World.Environment.NORMAL, World.Environment.NETHER, World.Environment.THE_END);
        WorldType type = null;
        if (fichier.contains("type")) {
            type = valeur(fichier, "type", WorldType.class, null,
                    WorldType.NORMAL, WorldType.FLAT, WorldType.LARGE_BIOMES, WorldType.AMPLIFIED);
        }
        Long graine = null;
        if (fichier.contains("graine")) {
            String texte = String.valueOf(fichier.get("graine")).trim();
            try {
                graine = Long.parseLong(texte);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("graine « " + texte + " » n'est pas un nombre entier");
            }
        }
        boolean structures = booleen(fichier, "structures", false);
        boolean charger = booleen(fichier, "charger", true);

        List<String> avertissements = new ArrayList<>();
        for (String cle : fichier.getKeys(true)) {
            if (!OPTIONS.contains(cle) && !cle.startsWith("regles.")) {
                avertissements.add("option « " + cle + " » inconnue");
            }
        }
        Difficulty difficulte = null;
        if (fichier.contains("difficulte")) {
            try {
                difficulte = valeur(fichier, "difficulte", Difficulty.class, null,
                        Difficulty.PEACEFUL, Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD);
            } catch (IllegalArgumentException e) {
                avertissements.add(e.getMessage());
            }
        }
        Boolean pvp = null;
        if (fichier.contains("pvp")) {
            try {
                pvp = booleen(fichier, "pvp", true);
            } catch (IllegalArgumentException e) {
                avertissements.add(e.getMessage());
            }
        }
        Apparitions apparitions = null;
        ConfigurationSection section = fichier.getConfigurationSection("apparitions");
        if (section != null) {
            try {
                apparitions = new Apparitions(booleen(section, "monstres", true),
                        booleen(section, "animaux", true));
            } catch (IllegalArgumentException e) {
                avertissements.add("apparitions." + e.getMessage());
            }
        } else if (fichier.contains("apparitions")) {
            avertissements.add("apparitions : une section avec monstres et animaux");
        }
        Map<String, String> regles = new LinkedHashMap<>();
        ConfigurationSection sectionRegles = fichier.getConfigurationSection("regles");
        if (sectionRegles != null) {
            for (String regle : sectionRegles.getKeys(false)) {
                Object v = sectionRegles.get(regle);
                if (v == null || v instanceof ConfigurationSection) {
                    avertissements.add("regles." + regle + " : une valeur simple (true, false ou un nombre)");
                } else {
                    regles.put(regle.trim().toLowerCase(Locale.ROOT), v.toString().trim());
                }
            }
        }
        GameMode modeDeJeu = null;
        if (fichier.contains("mode-de-jeu")) {
            try {
                modeDeJeu = valeur(fichier, "mode-de-jeu", GameMode.class, null,
                        GameMode.SURVIVAL, GameMode.CREATIVE, GameMode.ADVENTURE, GameMode.SPECTATOR);
            } catch (IllegalArgumentException e) {
                avertissements.add(e.getMessage());
            }
        }
        Point point = null;
        ConfigurationSection sectionPoint = fichier.getConfigurationSection("point-d-apparition");
        if (sectionPoint != null) {
            if (sectionPoint.get("x") instanceof Number x && sectionPoint.get("y") instanceof Number y
                    && sectionPoint.get("z") instanceof Number z) {
                point = new Point(x.doubleValue(), y.doubleValue(), z.doubleValue(),
                        (float) sectionPoint.getDouble("yaw", 0), (float) sectionPoint.getDouble("pitch", 0));
            } else {
                avertissements.add("point-d-apparition : x, y et z en nombres");
            }
        }
        return new Monde(nom, preset, environnement, type, graine, structures, charger, difficulte, pvp, apparitions,
                Map.copyOf(regles), modeDeJeu, point, List.copyOf(avertissements));
    }

    /** Ce qui ne peut changer que par un redémarrage, pour comparer deux lectures du même monde. */
    String generation() {
        return this.preset.toLowerCase(Locale.ROOT) + '|' + this.environnement + '|' + this.type + '|' + this.graine
                + '|' + this.structures;
    }

    @SafeVarargs
    private static <E extends Enum<E>> E valeur(ConfigurationSection section, String cle, Class<E> sorte, E defaut,
                                                E... permises) {
        if (!section.contains(cle)) {
            return defaut;
        }
        String texte = String.valueOf(section.get(cle)).trim();
        for (E e : permises) {
            if (e.name().equalsIgnoreCase(texte)) {
                return e;
            }
        }
        throw new IllegalArgumentException(cle + " « " + texte + " » : " + Arrays.stream(permises)
                .map(Enum::name).collect(Collectors.joining(", ")));
    }

    /** Un booléen écrit true ou false, toute autre valeur refusée. */
    private static boolean booleen(ConfigurationSection section, String cle, boolean defaut) {
        if (!section.contains(cle)) {
            return defaut;
        }
        Object v = section.get(cle);
        if (v instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException(cle + " « " + v + " » : true ou false");
    }
}
