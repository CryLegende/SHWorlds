package org.Cry_Legende.sHWorlds;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Difficulty;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LectureTest {

    private static YamlConfiguration yaml(String texte) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(texte);
        return y;
    }

    @Test
    void presetsDuJar() throws IOException, InvalidConfigurationException {
        YamlConfiguration config;
        try (InputStream flux = getClass().getResourceAsStream("/config.yml")) {
            config = yaml(new String(flux.readAllBytes(), StandardCharsets.UTF_8));
        }
        Preset vide = Preset.lire("vide", config.getConfigurationSection("presets.vide"));
        assertEquals(Preset.Sorte.VIDE, vide.sorte());
        assertEquals("the_void", vide.biome());
        Preset plat = Preset.lire("plat", config.getConfigurationSection("presets.plat"));
        assertEquals(Preset.Sorte.PLAT, plat.sorte());
        assertEquals(List.of(new Preset.Couche("bedrock", 1), new Preset.Couche("dirt", 2),
                new Preset.Couche("grass_block", 1)), plat.couches());
        assertEquals(4, plat.epaisseurTotale());
        Preset evenement = Preset.lire("evenement", config.getConfigurationSection("presets.evenement"));
        assertTrue(evenement.vanillaComplet());
    }

    @Test
    void presetFaux() throws InvalidConfigurationException {
        assertThrows(IllegalArgumentException.class, () -> Preset.lire("x", yaml("type: rond")));
        assertThrows(IllegalArgumentException.class, () -> Preset.lire("x", yaml("type: plat")));
        assertThrows(IllegalArgumentException.class,
                () -> Preset.lire("x", yaml("type: plat\ncouches:\n  - bloc: stone\n    epaisseur: zero")));
        assertFalse(Preset.lire("x", yaml("type: vanilla\ngrottes: false")).vanillaComplet());
    }

    @Test
    void mondeComplet() throws InvalidConfigurationException {
        Monde m = Monde.lire("Christmas", yaml("""
                preset: evenement
                environnement: normal
                type: NORMAL
                graine: 4617150093984333063
                structures: true
                difficulte: NORMAL
                pvp: true
                apparitions:
                  monstres: false
                  animaux: false
                regles:
                  random_tick_speed: 0
                mode-de-jeu: SURVIVAL
                point-d-apparition:
                  x: 0.5
                  y: 65
                  z: -3.5
                  yaw: 90
                """));
        assertEquals("evenement", m.preset());
        assertEquals(World.Environment.NORMAL, m.environnement());
        assertEquals(WorldType.NORMAL, m.type());
        assertEquals(4617150093984333063L, m.graine());
        assertTrue(m.structures());
        assertTrue(m.charger());
        assertEquals(Difficulty.NORMAL, m.difficulte());
        assertEquals(Boolean.TRUE, m.pvp());
        assertEquals(new Monde.Apparitions(false, false), m.apparitions());
        assertEquals("0", m.regles().get("random_tick_speed"));
        assertEquals(GameMode.SURVIVAL, m.modeDeJeu());
        assertEquals(new Monde.Point(0.5, 65, -3.5, 90, 0), m.apparition());
        assertTrue(m.avertissements().isEmpty());
    }

    @Test
    void mondeVideParDefaut() throws InvalidConfigurationException {
        Monde m = Monde.lire("arene", yaml("charger: false"));
        assertEquals("vide", m.preset());
        assertEquals(World.Environment.NORMAL, m.environnement());
        assertNull(m.type());
        assertNull(m.graine());
        assertFalse(m.structures());
        assertFalse(m.charger());
        assertNull(m.difficulte());
        assertNull(m.pvp());
        assertNull(m.apparitions());
        assertTrue(m.regles().isEmpty());
    }

    @Test
    void generationFausseRefuseLeMonde() {
        assertThrows(IllegalArgumentException.class, () -> Monde.lire("a", yaml("environnement: CUSTOM")));
        assertThrows(IllegalArgumentException.class, () -> Monde.lire("a", yaml("graine: abc")));
        assertThrows(IllegalArgumentException.class, () -> Monde.lire("a", yaml("structures: oui")));
        assertThrows(IllegalArgumentException.class, () -> Monde.lire("a", yaml("type: PLAT")));
    }

    @Test
    void regleFausseEstIgnoree() throws InvalidConfigurationException {
        Monde m = Monde.lire("a", yaml("""
                difficulte: NORMALE
                pvp: peut-etre
                mode-de-jeu: SURVIE
                apparitions:
                  monstres: non
                point-d-apparition:
                  x: 1
                """));
        assertNull(m.difficulte());
        assertNull(m.pvp());
        assertNull(m.modeDeJeu());
        assertNull(m.apparitions());
        assertNull(m.apparition());
        assertEquals(5, m.avertissements().size());
    }

    /** Une option mal écrite ne passe pas en silence ; les règles du jeu, elles, sont contrôlées par le jeu. */
    @Test
    void optionInconnueSignalee() throws InvalidConfigurationException {
        Monde m = Monde.lire("a", yaml("""
                difficultee: EASY
                apparitions:
                  monstre: false
                regles:
                  random_tick_speed: 3
                  une_regle_du_futur: true
                """));
        assertEquals(List.of("option « difficultee » inconnue", "option « apparitions.monstre » inconnue"), m.avertissements());
        assertNull(m.difficulte());
        assertEquals("true", m.regles().get("une_regle_du_futur"));
    }

    @Test
    void apparitionsPartielles() throws InvalidConfigurationException {
        assertEquals(new Monde.Apparitions(true, false), Monde.lire("a", yaml("apparitions:\n  animaux: false"))
                .apparitions());
    }

    @Test
    void generationComparee() throws InvalidConfigurationException {
        Monde a = Monde.lire("a", yaml("preset: vide\ndifficulte: EASY"));
        Monde b = Monde.lire("a", yaml("preset: VIDE\ndifficulte: HARD"));
        Monde c = Monde.lire("a", yaml("preset: plat"));
        assertEquals(a.generation(), b.generation());
        assertFalse(a.generation().equals(c.generation()));
    }

    @Test
    void fauteDeYamlSurUneLigne(@TempDir Path dossier) throws IOException {
        Path fichier = Files.writeString(dossier.resolve("noel.yml"), "preset: evenement\n  graine: [\n");
        String raison = SHWorlds.raison(assertThrows(InvalidConfigurationException.class, () -> FichierConfig.lire(fichier)));
        assertFalse(raison.contains("\n") || raison.contains("noel.yml"), raison);
        assertTrue(raison.startsWith("ligne 2"), raison);
    }
}
