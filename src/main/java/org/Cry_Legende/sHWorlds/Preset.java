package org.Cry_Legende.sHWorlds;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Un preset de génération de config.yml : ce que deviennent les chunks neufs d'un monde. Lu sans le serveur ; le biome
 * et les blocs ne sont résolus qu'à la création du générateur ({@link Generateurs}).
 */
record Preset(String nom, Sorte sorte, String biome, List<Couche> couches, boolean grottes, boolean decorations,
              boolean creatures) {

    enum Sorte {
        VIDE, PLAT, VANILLA
    }

    /** Une couche du preset plat : un bloc (identifiant du jeu, états compris) sur une épaisseur en blocs. */
    record Couche(String bloc, int epaisseur) {
    }

    /** Le vide sans biome choisi, pour le monde principal quand bukkit.yml nomme un preset qui n'existe pas. */
    static final Preset VIDE_DE_SECOURS = new Preset("vide", Sorte.VIDE, "the_void", List.of(), false, false, false);

    /** Vrai quand le jeu génère tout lui-même : aucun générateur à poser, le monde suit ses réglages enregistrés. */
    boolean vanillaComplet() {
        return this.sorte == Sorte.VANILLA && this.grottes && this.decorations && this.creatures;
    }

    /** Épaisseur totale des couches (0 hors preset plat). */
    int epaisseurTotale() {
        int total = 0;
        for (Couche couche : this.couches) {
            total += couche.epaisseur();
        }
        return total;
    }

    /**
     * Lit le preset {@code nom} de la section {@code presets} de config.yml.
     *
     * @throws IllegalArgumentException quand une valeur est fausse ; le message dit laquelle
     */
    static Preset lire(String nom, ConfigurationSection section) {
        String type = section.getString("type", "");
        Sorte sorte = switch (type.toLowerCase(Locale.ROOT)) {
            case "vide" -> Sorte.VIDE;
            case "plat" -> Sorte.PLAT;
            case "vanilla" -> Sorte.VANILLA;
            default -> throw new IllegalArgumentException("type « " + type + " » : vide, plat ou vanilla");
        };
        String biome = section.getString("biome", sorte == Sorte.VIDE ? "the_void" : "plains").trim();
        List<Couche> couches = new ArrayList<>();
        if (sorte == Sorte.PLAT) {
            for (Map<?, ?> ligne : section.getMapList("couches")) {
                Object bloc = ligne.get("bloc");
                Object epaisseur = ligne.get("epaisseur");
                if (bloc == null || bloc.toString().isBlank()) {
                    throw new IllegalArgumentException("couches : une couche sans bloc");
                }
                int e;
                try {
                    e = epaisseur == null ? 1 : Integer.parseInt(epaisseur.toString().trim());
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("couches : épaisseur « " + epaisseur + " » de " + bloc
                            + " n'est pas un nombre");
                }
                if (e < 1) {
                    throw new IllegalArgumentException("couches : épaisseur " + e + " de " + bloc + " (1 au moins)");
                }
                couches.add(new Couche(bloc.toString().trim(), e));
            }
            if (couches.isEmpty()) {
                throw new IllegalArgumentException("couches : aucune couche");
            }
        }
        return new Preset(nom, sorte, biome, List.copyOf(couches), section.getBoolean("grottes", true),
                section.getBoolean("decorations", true), section.getBoolean("creatures", true));
    }
}
