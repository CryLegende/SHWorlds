package org.Cry_Legende.sHWorlds;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/**
 * Les générateurs des presets. Aucun ne garde d'état : un même générateur sert à tous les chunks d'un monde, sur tous
 * les fils de génération à la fois, sans verrou.
 */
final class Generateurs {

    private Generateurs() {
    }

    /**
     * Le générateur d'un preset, ou null pour un preset vanilla complet (le jeu génère tout lui-même).
     *
     * @param structures valeur « structures » du monde, pour un preset vanilla dont une étape est coupée
     * @throws IllegalArgumentException biome ou bloc inconnu du jeu
     */
    static ChunkGenerator pour(Preset preset, boolean structures) {
        return switch (preset.sorte()) {
            case VIDE -> new Vide(preset.nom(), biome(preset.biome()));
            case PLAT -> new Plat(preset.nom(), biome(preset.biome()), couches(preset));
            case VANILLA -> preset.vanillaComplet() ? null : new VanillaReglee(preset, structures);
        };
    }

    /** Le générateur demandé par bukkit.yml : jamais null, un preset vanilla complet passe par le jeu sans rien couper. */
    static ChunkGenerator pourBukkitYml(Preset preset) {
        ChunkGenerator generateur = pour(preset, true);
        return generateur != null ? generateur : new VanillaReglee(preset, true);
    }

    static Biome biome(String identifiant) {
        NamespacedKey cle = NamespacedKey.fromString(identifiant.toLowerCase(java.util.Locale.ROOT));
        Biome biome = cle == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(cle);
        if (biome == null) {
            throw new IllegalArgumentException("biome « " + identifiant + " » inconnu du jeu");
        }
        return biome;
    }

    private static BlockData[] couches(Preset preset) {
        List<Preset.Couche> couches = preset.couches();
        BlockData[] blocs = new BlockData[preset.epaisseurTotale()];
        int y = 0;
        for (Preset.Couche couche : couches) {
            BlockData bloc;
            try {
                bloc = Bukkit.createBlockData(couche.bloc().toLowerCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("bloc « " + couche.bloc() + " » inconnu du jeu");
            }
            for (int i = 0; i < couche.epaisseur(); i++) {
                blocs[y++] = bloc;
            }
        }
        return blocs;
    }

    /** Un générateur de SHWorlds, qui sait de quel preset il vient. */
    interface DePreset {
        String preset();
    }

    /** Un seul biome partout. */
    static final class BiomeFixe extends BiomeProvider {

        private final Biome biome;
        private final List<Biome> liste;

        BiomeFixe(Biome biome) {
            this.biome = biome;
            this.liste = List.of(biome);
        }

        @Override
        public Biome getBiome(WorldInfo monde, int x, int y, int z) {
            return this.biome;
        }

        @Override
        public List<Biome> getBiomes(WorldInfo monde) {
            return this.liste;
        }
    }

    /**
     * Le vide : aucune étape ne tourne (toutes les « shouldGenerate » valent false et aucune méthode de génération
     * n'est écrite), le chunk sort vide de la génération. Point d'apparition d'un monde neuf : 0 64 0.
     */
    static final class Vide extends ChunkGenerator implements DePreset {

        private final String preset;
        private final BiomeFixe biomes;

        Vide(String preset, Biome biome) {
            this.preset = preset;
            this.biomes = new BiomeFixe(biome);
        }

        @Override
        public String preset() {
            return this.preset;
        }

        @Override
        public BiomeProvider getDefaultBiomeProvider(WorldInfo monde) {
            return this.biomes;
        }

        @Override
        public Location getFixedSpawnLocation(World monde, Random hasard) {
            return new Location(monde, 0, 64, 0);
        }

        @Override
        public boolean shouldGenerateNoise() {
            return false;
        }

        @Override
        public boolean shouldGenerateSurface() {
            return false;
        }

        @Override
        public boolean shouldGenerateCaves() {
            return false;
        }

        @Override
        public boolean shouldGenerateDecorations() {
            return false;
        }

        @Override
        public boolean shouldGenerateMobs() {
            return false;
        }

        @Override
        public boolean shouldGenerateStructures() {
            return false;
        }
    }

    /** Des couches de blocs depuis le bas du monde, rien d'autre. Point d'apparition d'un monde neuf : sur la couche du haut. */
    static final class Plat extends ChunkGenerator implements DePreset {

        private final String preset;
        private final BiomeFixe biomes;
        /** Le bloc de chaque hauteur, depuis le bas du monde. */
        private final BlockData[] blocs;

        Plat(String preset, Biome biome, BlockData[] blocs) {
            this.preset = preset;
            this.biomes = new BiomeFixe(biome);
            this.blocs = blocs;
        }

        @Override
        public String preset() {
            return this.preset;
        }

        @Override
        public BiomeProvider getDefaultBiomeProvider(WorldInfo monde) {
            return this.biomes;
        }

        @Override
        public void generateNoise(WorldInfo monde, Random hasard, int chunkX, int chunkZ, ChunkData chunk) {
            int bas = chunk.getMinHeight();
            int i = 0;
            while (i < this.blocs.length) {
                // une couche d'un même bloc en une seule fois
                int fin = i;
                while (fin + 1 < this.blocs.length && this.blocs[fin + 1] == this.blocs[i]) {
                    fin++;
                }
                chunk.setRegion(0, bas + i, 0, 16, bas + fin + 1, 16, this.blocs[i]);
                i = fin + 1;
            }
        }

        @Override
        public int getBaseHeight(WorldInfo monde, Random hasard, int x, int z, HeightMap carte) {
            return monde.getMinHeight() + this.blocs.length;
        }

        @Override
        public Location getFixedSpawnLocation(World monde, Random hasard) {
            return new Location(monde, 0.5, monde.getMinHeight() + this.blocs.length, 0.5);
        }

        @Override
        public boolean shouldGenerateNoise() {
            return false;
        }

        @Override
        public boolean shouldGenerateSurface() {
            return false;
        }

        @Override
        public boolean shouldGenerateCaves() {
            return false;
        }

        @Override
        public boolean shouldGenerateDecorations() {
            return false;
        }

        @Override
        public boolean shouldGenerateMobs() {
            return false;
        }

        @Override
        public boolean shouldGenerateStructures() {
            return false;
        }
    }

    /** La génération du jeu, avec les étapes du preset coupées (grottes, décorations, créatures). */
    static final class VanillaReglee extends ChunkGenerator implements DePreset {

        private final String preset;
        private final boolean grottes;
        private final boolean decorations;
        private final boolean creatures;
        private final boolean structures;

        VanillaReglee(Preset preset, boolean structures) {
            this.preset = preset.nom();
            this.grottes = preset.grottes();
            this.decorations = preset.decorations();
            this.creatures = preset.creatures();
            this.structures = structures;
        }

        @Override
        public String preset() {
            return this.preset;
        }

        @Override
        public boolean shouldGenerateNoise() {
            return true;
        }

        @Override
        public boolean shouldGenerateSurface() {
            return true;
        }

        @Override
        public boolean shouldGenerateCaves() {
            return this.grottes;
        }

        @Override
        public boolean shouldGenerateDecorations() {
            return this.decorations;
        }

        @Override
        public boolean shouldGenerateMobs() {
            return this.creatures;
        }

        @Override
        public boolean shouldGenerateStructures() {
            return this.structures;
        }
    }
}
