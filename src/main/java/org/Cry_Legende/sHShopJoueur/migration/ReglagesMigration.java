package org.Cry_Legende.sHShopJoueur.migration;

import org.bukkit.configuration.ConfigurationSection;

/** Section « migration » de config.yml : reprise des shops ChestShop. */
public record ReglagesMigration(boolean auto, int msParTick, int chunksEnMemeTemps, String journal, String positions, int historiqueJours) {

    public static ReglagesMigration lire(ConfigurationSection c) {
        if (c == null) {
            return new ReglagesMigration(false, 4, 4, "plugins/ChestShop/ChestShop.log", "plugins/SHShopJoueur/migration/positions.txt", 30);
        }
        int ms = c.getInt("ms-par-tick", 4);
        int chunks = c.getInt("chunks-en-meme-temps", 4);
        int jours = c.getInt("historique-jours", 30);
        if (ms < 1 || ms > 40) {
            throw new IllegalArgumentException("migration.ms-par-tick : de 1 à 40 attendu");
        }
        if (chunks < 1 || chunks > 32) {
            throw new IllegalArgumentException("migration.chunks-en-meme-temps : de 1 à 32 attendu");
        }
        if (jours < 0 || jours > 365) {
            throw new IllegalArgumentException("migration.historique-jours : de 0 à 365 attendu");
        }
        return new ReglagesMigration(c.getBoolean("auto", false), ms, chunks, c.getString("journal", "plugins/ChestShop/ChestShop.log"),
                c.getString("positions", "plugins/SHShopJoueur/migration/positions.txt"), jours);
    }
}
