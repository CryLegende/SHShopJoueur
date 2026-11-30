package org.Cry_Legende.sHShopJoueur.donnees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/**
 * Pseudos des joueurs, gardés en mémoire et en base. On ne demande jamais un pseudo au serveur pendant un échange :
 * pour un joueur hors ligne, le serveur irait lire son fichier sur le disque.
 */
public final class Noms {

    private final BaseDeDonnees base;
    private final Executor arrierePlan;
    private final Map<UUID, String> noms = new ConcurrentHashMap<>();

    public Noms(BaseDeDonnees base, Executor arrierePlan) {
        this.base = base;
        this.arrierePlan = arrierePlan;
    }

    public void charger() throws SQLException {
        try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement(
                "SELECT uuid, nom FROM " + this.base.table("noms"));
             ResultSet r = s.executeQuery()) {
            while (r.next()) {
                this.noms.put(UUID.fromString(r.getString(1)), r.getString(2));
            }
        }
    }

    /** Le pseudo connu de ce joueur, ou « ? ». */
    /** Tous les pseudos connus (copie). */
    public Map<UUID, String> tous() {
        return Map.copyOf(this.noms);
    }

    /**
     * Pseudo d'un joueur : celui retenu par le plugin, sinon celui que le serveur connaît (joueur déjà venu avant
     * l'installation, propriétaire d'un shop repris de ChestShop), retenu à son tour ; « ? » si personne ne le connaît.
     */
    public String nom(UUID joueur) {
        String nom = this.noms.get(joueur);
        if (nom != null) {
            return nom;
        }
        String duServeur = org.bukkit.Bukkit.getOfflinePlayer(joueur).getName();
        if (duServeur == null) {
            return "?";
        }
        this.noms.putIfAbsent(joueur, duServeur);
        return duServeur;
    }

    /** Vrai si le plugin a déjà ce pseudo (connexion ou reprise). */
    public boolean connu(UUID joueur) {
        return this.noms.containsKey(joueur);
    }

    /** À la connexion : retient le pseudo (et l'écrit en base s'il a changé). */
    public void vu(UUID joueur, String nom) {
        String ancien = this.noms.put(joueur, nom);
        if (nom.equals(ancien)) {
            return;
        }
        this.arrierePlan.execute(() -> {
            try (Connection c = this.base.connexion(); PreparedStatement s = c.prepareStatement("INSERT INTO "
                    + this.base.table("noms") + " (uuid, nom, vu_le) VALUES (?,?,?) ON DUPLICATE KEY UPDATE nom = VALUES(nom), "
                    + "vu_le = VALUES(vu_le)")) {
                s.setString(1, joueur.toString());
                s.setString(2, nom);
                s.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
                s.executeUpdate();
            } catch (SQLException ignored) {
                // Le pseudo reste en mémoire ; il sera réécrit à la prochaine connexion.
            }
        });
    }
}
