package org.Cry_Legende.sHWorlds;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

/** Textes de messages.yml. Une clé absente du fichier du serveur prend le texte du jar ; un texte vide n'est pas envoyé. */
final class Textes {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&').hexColors().build();

    private final YamlConfiguration messages;

    Textes(YamlConfiguration messages) {
        this.messages = messages;
    }

    /** Texte brut d'une clé, "" si vide. */
    String brut(String cle) {
        String texte = this.messages.getString(cle);
        return texte == null ? "" : texte;
    }

    /** « oui » ou « non » de messages.yml. */
    String ouiNon(boolean valeur) {
        return brut(valeur ? "mots.oui" : "mots.non");
    }

    /** Envoie le texte d'une clé, ses variables remplacées ({nom}, valeur, {nom}, valeur...). */
    void envoyer(CommandSender destinataire, String cle, String... variables) {
        String texte = brut(cle);
        if (texte.isEmpty()) {
            return;
        }
        for (int i = 0; i + 1 < variables.length; i += 2) {
            texte = texte.replace(variables[i], variables[i + 1]);
        }
        Component composant = LEGACY.deserialize(texte);
        destinataire.sendMessage(composant);
    }
}
