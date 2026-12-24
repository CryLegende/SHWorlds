package org.Cry_Legende.sHWorlds;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.GameRule;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.SpawnCategory;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Applique à un monde chargé les règles de son fichier. Sur le fil principal. */
final class Regles {

    /**
     * Les créatures qui ne sont pas des monstres : celles que coupe « animaux: false ». MISC (villageois, golems…) n'apparaît
     * jamais de soi-même, le serveur n'y accepte aucune limite.
     */
    private static final Set<SpawnCategory> ANIMAUX = EnumSet.complementOf(EnumSet.of(SpawnCategory.MONSTER, SpawnCategory.MISC));

    private Regles() {
    }

    /** Applique les règles ; rend les valeurs refusées par le jeu, une phrase chacune. */
    static List<String> appliquer(World monde, Monde reglages) {
        List<String> refus = new ArrayList<>();
        for (Map.Entry<String, String> regle : reglages.regles().entrySet()) {
            String faute = regle(monde, regle.getKey(), regle.getValue());
            if (faute != null) {
                refus.add(faute);
            }
        }
        if (reglages.difficulte() != null && monde.getDifficulty() != reglages.difficulte()) {
            monde.setDifficulty(reglages.difficulte());
        }
        if (reglages.pvp() != null) {
            changer(monde, GameRules.PVP, reglages.pvp());
        }
        Monde.Apparitions apparitions = reglages.apparitions();
        if (apparitions != null) {
            boolean quelqueChose = apparitions.monstres() || apparitions.animaux();
            changer(monde, GameRules.SPAWN_MOBS, quelqueChose);
            if (quelqueChose) {
                changer(monde, GameRules.SPAWN_MONSTERS, apparitions.monstres());
            }
            // 0 : le serveur ne cherche plus où faire apparaître la catégorie ; -1 : la limite de sa configuration
            for (SpawnCategory categorie : ANIMAUX) {
                monde.setSpawnLimit(categorie, apparitions.animaux() ? -1 : 0);
            }
        }
        Monde.Point point = reglages.apparition();
        if (point != null) {
            monde.setSpawnLocation(new Location(monde, point.x(), point.y(), point.z(), point.yaw(), point.pitch()));
        }
        return refus;
    }

    private static <T> void changer(World monde, GameRule<T> regle, T valeur) {
        if (!valeur.equals(monde.getGameRuleValue(regle))) {
            monde.setGameRule(regle, valeur);
        }
    }

    /** Pose une règle par son nom du jeu ; rend la faute, ou null. */
    @SuppressWarnings("unchecked")
    private static String regle(World monde, String nom, String texte) {
        NamespacedKey cle = NamespacedKey.fromString(nom);
        GameRule<?> regle = cle == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.GAME_RULE).get(cle);
        if (regle == null) {
            return "regles." + nom + " : règle inconnue du jeu";
        }
        Object valeur;
        if (regle.getType() == Boolean.class) {
            if (!texte.equalsIgnoreCase("true") && !texte.equalsIgnoreCase("false")) {
                return "regles." + nom + " « " + texte + " » : true ou false";
            }
            valeur = Boolean.parseBoolean(texte);
        } else if (regle.getType() == Integer.class) {
            try {
                valeur = Integer.parseInt(texte);
            } catch (NumberFormatException e) {
                return "regles." + nom + " « " + texte + " » : un nombre entier";
            }
        } else {
            return "regles." + nom + " : valeur de type " + regle.getType().getSimpleName() + " non prise en charge";
        }
        try {
            changer(monde, (GameRule<Object>) regle, valeur);
        } catch (IllegalArgumentException e) {
            return "regles." + nom + " « " + texte + " » refusée par le jeu : " + e.getMessage();
        }
        return null;
    }
}
