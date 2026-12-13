package org.Cry_Legende.sHShopJoueur.ile;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.enums.BankAction;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.IslandPrivilege;
import com.bgsoftware.superiorskyblock.api.island.bank.BankTransaction;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.Cry_Legende.sHShopJoueur.Permissions;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Un shop appartient à l'île où il est posé (son numéro est gardé sur le shop). Ses droits sont les privilèges
 * SuperiorSkyblock2 de cette île, réglés par le chef dans /is permissions : le gérer (menu, prix, pause, objet, réserve)
 * demande d'être membre ou coop avec CHEST_ACCESS, le retirer demande en plus BREAK, fixer ou monter un prix de rachat
 * (qui dépense la banque) demande en plus WITHDRAW_MONEY. Le chef a tout, le staff (shshopjoueur.bypass) aussi. Les
 * membres et coops de l'île n'échangent jamais avec ses shops. L'argent d'un shop est celui de la banque de l'île. Un shop
 * hors d'une île (ou sans SuperiorSkyblock2) reste à celui qui l'a posé, payé dans son porte-monnaie.
 */
public final class AccesIle {

    /** Les privilèges de l'île qui comptent pour un shop. */
    public enum Droit {
        GERER("CHEST_ACCESS"),
        RETIRER("BREAK"),
        RACHETER("WITHDRAW_MONEY");

        final String privilege;

        Droit(String privilege) {
            this.privilege = privilege;
        }
    }

    /** Le nom d'une île : celui donné par son chef (vide s'il n'en a pas), et son chef. */
    public record NomIle(String nom, UUID chef) {
    }

    private final boolean superiorSkyblock;

    public AccesIle(Server serveur) {
        this.superiorSkyblock = serveur.getPluginManager().isPluginEnabled("SuperiorSkyblock2");
    }

    public boolean superiorSkyblock() {
        return this.superiorSkyblock;
    }

    /** Numéro de l'île du shop, si elle existe encore ; null pour un shop hors d'une île. */
    private UUID ile(Shop shop) {
        UUID ile = shop.ile();
        return ile != null && this.superiorSkyblock && Ssb.existe(ile) ? ile : null;
    }

    /** Le shop est-il à une île (et non à celui qui l'a posé) ? */
    public boolean aUneIle(Shop shop) {
        return ile(shop) != null;
    }

    /** Le staff, ou un gérant du shop (voir {@link #gerant}). */
    public boolean gere(Player joueur, Shop shop) {
        return joueur.hasPermission(Permissions.BYPASS) || gerant(joueur, shop);
    }

    /**
     * Gérant du shop, staff non compris : membre ou coop de son île avec CHEST_ACCESS ; shop hors d'une île : celui qui
     * l'a posé.
     */
    public boolean gerant(Player joueur, Shop shop) {
        return aLeDroit(joueur, shop, Droit.GERER);
    }

    /** Gérant qui a aussi ce droit de l'île (le staff a tous les droits). */
    public boolean peut(Player joueur, Shop shop, Droit droit) {
        if (joueur.hasPermission(Permissions.BYPASS)) {
            return true;
        }
        return aLeDroit(joueur, shop, Droit.GERER) && (droit == Droit.GERER || aLeDroit(joueur, shop, droit));
    }

    /**
     * Pour un shop pas encore créé sur cette île (null hors d'une île) : le staff, ou un gérant de l'île qui a aussi ce
     * droit. Hors d'une île : permis.
     */
    public boolean peutSurIle(Player joueur, UUID ile, Droit droit) {
        if (joueur.hasPermission(Permissions.BYPASS) || ile == null || !this.superiorSkyblock || !Ssb.existe(ile)) {
            return true;
        }
        return Ssb.aLeDroit(ile, joueur.getUniqueId(), Droit.GERER.privilege)
                && (droit == Droit.GERER || Ssb.aLeDroit(ile, joueur.getUniqueId(), droit.privilege));
    }

    private boolean aLeDroit(Player joueur, Shop shop, Droit droit) {
        UUID ile = ile(shop);
        if (ile == null) {
            return joueur.getUniqueId().equals(shop.proprietaire());
        }
        return Ssb.aLeDroit(ile, joueur.getUniqueId(), droit.privilege);
    }

    /** Membre ou coop de l'île de ce shop (pour un shop hors d'une île : celui qui l'a posé) : il n'échange pas avec lui. */
    public boolean deLIle(UUID joueur, Shop shop) {
        UUID ile = ile(shop);
        return ile == null ? joueur.equals(shop.proprietaire()) : Ssb.membreOuCoop(ile, joueur);
    }

    /** Les membres de l'île du shop qui le gèrent (CHEST_ACCESS), chef compris ; hors d'une île, celui qui l'a posé. */
    public List<UUID> gerants(Shop shop) {
        UUID ile = ile(shop);
        return ile == null ? List.of(shop.proprietaire()) : Ssb.membresAvec(ile, Droit.GERER.privilege);
    }

    /**
     * À qui reviennent les objets d'un shop retiré : au gérant qui le retire, sinon (staff, île supprimée, coffre détruit)
     * au chef de son île, sinon à celui qui l'a posé.
     */
    public UUID destinataire(Player qui, Shop shop) {
        if (qui != null && gerant(qui, shop)) {
            return qui.getUniqueId();
        }
        UUID ile = ile(shop);
        UUID chef = ile == null ? null : Ssb.chef(ile);
        return chef != null ? chef : shop.proprietaire();
    }

    /** Nom de l'île du shop, null pour un shop hors d'une île. */
    public NomIle nomIle(Shop shop) {
        UUID ile = ile(shop);
        return ile == null ? null : Ssb.nom(ile);
    }

    /** Nom de cette île, null si elle n'existe pas. */
    public NomIle nomIle(UUID ile) {
        return ile != null && this.superiorSkyblock && Ssb.existe(ile) ? Ssb.nom(ile) : null;
    }

    /** L'île dont ce joueur gère les shops (membre avec CHEST_ACCESS), vide s'il n'en a pas ou n'a pas ce droit. */
    public Optional<UUID> ileGeree(UUID joueur) {
        if (!this.superiorSkyblock) {
            return Optional.empty();
        }
        Optional<UUID> ile = Ssb.numeroIleDuJoueur(joueur);
        return ile.filter(i -> Ssb.aLeDroit(i, joueur, Droit.GERER.privilege));
    }

    // ------------------------------------------------------------------ banque de l'île (en centimes)

    /** Ce que la banque de l'île contient, arrondi au centime inférieur ; -1 si l'île n'existe pas. */
    public long soldeBanque(UUID ile) {
        return this.superiorSkyblock && ile != null ? Ssb.solde(ile) : -1;
    }

    /** Dépôt d'administration (sans plafond, rien n'est pris à un joueur) ; faux si l'île n'existe pas ou refuse. */
    public boolean deposerBanque(UUID ile, long centimes) {
        return this.superiorSkyblock && ile != null && Ssb.deposer(ile, centimes);
    }

    /**
     * Retrait d'administration, seulement si la banque a de quoi payer ; faux sinon (rien n'est retiré). Sur le fil du
     * serveur.
     */
    public boolean retirerBanque(UUID ile, long centimes) {
        return this.superiorSkyblock && ile != null && Ssb.retirer(ile, centimes);
    }

    /** Membre de l'île de ce lieu (son chef compris) : il voit les points de niveau des Coffres boutique posés là. */
    public boolean membre(Player joueur, Location lieu) {
        return this.superiorSkyblock && Ssb.membre(joueur, lieu);
    }

    /** Le joueur peut venir sur l'île de ce lieu : île ouverte aux visiteurs (ou il en est membre) et pas banni. */
    /** Île fermée aux visiteurs à cet endroit (sans SuperiorSkyblock2 : jamais). Sur le fil du serveur. */
    public boolean ileFermee(org.Cry_Legende.sHShopJoueur.boutique.CleBloc bloc) {
        if (!this.superiorSkyblock) {
            return false;
        }
        org.bukkit.World monde = org.bukkit.Bukkit.getWorld(bloc.monde());
        return monde != null && Ssb.fermee(new Location(monde, bloc.x(), bloc.y(), bloc.z()));
    }

    public boolean peutVisiter(Player joueur, Location lieu) {
        if (joueur.hasPermission(Permissions.BYPASS)) {
            return true;
        }
        return !this.superiorSkyblock || Ssb.visiteAutorisee(joueur, lieu);
    }

    /** Une île : son numéro, le nom de son chef, et les lieux qui en font partie (tous ses mondes). */
    public record Ile(java.util.UUID id, String chef, java.util.function.Predicate<Location> contient) {
    }

    /** Numéro et chef de l'île d'un lieu. */
    public record IleDeLieu(java.util.UUID id, java.util.UUID chef) {
    }

    /** Numéro et chef de l'île de ce lieu (pas le spawn) ; vide hors d'une île ou sans SuperiorSkyblock2. Sûr depuis tous les fils. */
    public java.util.Optional<IleDeLieu> ileEtChefDe(Location lieu) {
        return this.superiorSkyblock ? Ssb.ileEtChefDe(lieu) : java.util.Optional.empty();
    }

    /** Numéro de l'île de ce lieu (pas le spawn) ; vide hors d'une île ou sans SuperiorSkyblock2. Sûr depuis tous les fils. */
    public java.util.Optional<java.util.UUID> numeroIleDe(Location lieu) {
        return this.superiorSkyblock ? Ssb.numeroIleDe(lieu) : java.util.Optional.empty();
    }

    /** Numéro de l'île de ce joueur (chef ou membre, connecté ou non) ; vide s'il n'en a pas. Sûr depuis tous les fils. */
    public java.util.Optional<java.util.UUID> numeroIleDuJoueur(java.util.UUID joueur) {
        return this.superiorSkyblock ? Ssb.numeroIleDuJoueur(joueur) : java.util.Optional.empty();
    }

    /** L'île de ce joueur (chef ou membre), d'après son pseudo ; vide s'il n'en a pas. Sur le fil du serveur. */
    public java.util.Optional<Ile> ileDuJoueur(String pseudo) {
        return this.superiorSkyblock ? Ssb.ileDuJoueur(pseudo) : java.util.Optional.empty();
    }

    /** L'île de ce lieu (pas le spawn) ; vide hors d'une île. Sur le fil du serveur. */
    public java.util.Optional<Ile> ileDe(Location lieu) {
        return this.superiorSkyblock ? Ssb.ileDe(lieu) : java.util.Optional.empty();
    }

    /** Appels à SuperiorSkyblock2, dans une classe à part chargée seulement quand le plugin est là. */
    private static final class Ssb {

        private static final java.util.Map<String, IslandPrivilege> PRIVILEGES = new java.util.concurrent.ConcurrentHashMap<>();

        private static IslandPrivilege privilege(String nom) {
            IslandPrivilege p = PRIVILEGES.get(nom);
            if (p == null) {
                p = IslandPrivilege.getByName(nom);
                PRIVILEGES.put(nom, p);
            }
            return p;
        }

        private static Island parNumero(UUID ile) {
            return SuperiorSkyblockAPI.getGrid().getIslandByUUID(ile);
        }

        static boolean existe(UUID ile) {
            Island i = parNumero(ile);
            return i != null && !i.isSpawn();
        }

        /** Membre ou coop de l'île avec ce privilège (le chef les a tous). */
        static boolean aLeDroit(UUID numero, UUID joueur, String nomPrivilege) {
            Island ile = parNumero(numero);
            SuperiorPlayer sp = ile == null ? null : SuperiorSkyblockAPI.getPlayer(joueur);
            if (sp == null || !(ile.isMember(sp) || ile.isCoop(sp))) {
                return false;
            }
            return ile.hasPermission(sp, privilege(nomPrivilege));
        }

        static boolean membreOuCoop(UUID numero, UUID joueur) {
            Island ile = parNumero(numero);
            SuperiorPlayer sp = ile == null ? null : SuperiorSkyblockAPI.getPlayer(joueur);
            return sp != null && (ile.isMember(sp) || ile.isCoop(sp));
        }

        static List<UUID> membresAvec(UUID numero, String nomPrivilege) {
            Island ile = parNumero(numero);
            if (ile == null) {
                return List.of();
            }
            IslandPrivilege p = privilege(nomPrivilege);
            List<UUID> out = new java.util.ArrayList<>();
            for (SuperiorPlayer membre : ile.getIslandMembers(true)) {
                if (ile.hasPermission(membre, p)) {
                    out.add(membre.getUniqueId());
                }
            }
            return out;
        }

        static UUID chef(UUID numero) {
            Island ile = parNumero(numero);
            SuperiorPlayer chef = ile == null ? null : ile.getOwner();
            return chef == null ? null : chef.getUniqueId();
        }

        static NomIle nom(UUID numero) {
            Island ile = parNumero(numero);
            if (ile == null) {
                return null;
            }
            SuperiorPlayer chef = ile.getOwner();
            String nom = ile.getRawName();
            return new NomIle(nom == null ? "" : nom.trim(), chef == null ? null : chef.getUniqueId());
        }

        static long solde(UUID numero) {
            Island ile = parNumero(numero);
            if (ile == null) {
                return -1;
            }
            BigDecimal solde = ile.getIslandBank().getBalance();
            return solde.signum() <= 0 ? 0 : solde.movePointRight(2).setScale(0, java.math.RoundingMode.DOWN).longValueExact();
        }

        static boolean deposer(UUID numero, long centimes) {
            Island ile = parNumero(numero);
            if (ile == null || ile.isSpawn()) {
                return false;
            }
            BigDecimal montant = BigDecimal.valueOf(centimes, 2);
            BigDecimal avant = ile.getIslandBank().getBalance();
            try {
                BankTransaction t = ile.getIslandBank().depositAdminMoney(org.bukkit.Bukkit.getConsoleSender(), montant);
                return t != null && t.getAction() == BankAction.DEPOSIT_COMPLETED;
            } catch (RuntimeException e) {
                // une erreur après le dépôt (menus, classement de SuperiorSkyblock2) : le solde dit s'il est passé
                return ile.getIslandBank().getBalance().compareTo(avant.add(montant)) >= 0;
            }
        }

        static boolean retirer(UUID numero, long centimes) {
            Island ile = parNumero(numero);
            if (ile == null || ile.isSpawn()) {
                return false;
            }
            BigDecimal montant = BigDecimal.valueOf(centimes, 2);
            if (ile.getIslandBank().getBalance().compareTo(montant) < 0) {
                return false;
            }
            BigDecimal avant = ile.getIslandBank().getBalance();
            BankTransaction t;
            try {
                t = ile.getIslandBank().withdrawAdminMoney(org.bukkit.Bukkit.getConsoleSender(), montant);
            } catch (RuntimeException e) {
                // une erreur après le retrait : le solde dit s'il est passé
                if (ile.getIslandBank().getBalance().compareTo(avant.subtract(montant)) > 0) {
                    return false;
                }
                t = null;
            }
            // passé = sans raison d'échec : le SSB2 d'origine écrit DEPOSIT_COMPLETED pour un retrait d'administration réussi
            if (t != null && ((t.getFailureReason() != null && !t.getFailureReason().isEmpty())
                    || t.getAction() == BankAction.WITHDRAW_FAILED || t.getAction() == BankAction.DEPOSIT_FAILED)) {
                return false;
            }
            if (ile.getIslandBank().getBalance().signum() < 0) {
                // un autre retrait est passé entre-temps : celui-ci est rendu, la banque ne descend jamais sous zéro
                ile.getIslandBank().depositAdminMoney(org.bukkit.Bukkit.getConsoleSender(), montant);
                return false;
            }
            return true;
        }

        static java.util.Optional<Ile> ileDuJoueur(String pseudo) {
            SuperiorPlayer joueur = SuperiorSkyblockAPI.getPlayer(pseudo);
            Island ile = joueur == null ? null : joueur.getIsland();
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(vers(ile));
        }

        static java.util.Optional<IleDeLieu> ileEtChefDe(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            SuperiorPlayer chef = ile == null || ile.isSpawn() ? null : ile.getOwner();
            return chef == null ? java.util.Optional.empty() : java.util.Optional.of(new IleDeLieu(ile.getUniqueId(), chef.getUniqueId()));
        }

        static java.util.Optional<java.util.UUID> numeroIleDe(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(ile.getUniqueId());
        }

        static java.util.Optional<java.util.UUID> numeroIleDuJoueur(java.util.UUID joueur) {
            SuperiorPlayer membre = SuperiorSkyblockAPI.getPlayer(joueur);
            Island ile = membre == null ? null : membre.getIsland();
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(ile.getUniqueId());
        }

        static java.util.Optional<Ile> ileDe(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            return ile == null || ile.isSpawn() ? java.util.Optional.empty() : java.util.Optional.of(vers(ile));
        }

        private static Ile vers(Island ile) {
            SuperiorPlayer chef = ile.getOwner();
            return new Ile(ile.getUniqueId(), chef == null ? "?" : chef.getName(), ile::isInside);
        }

        static boolean fermee(Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            return ile != null && ile.isLocked();
        }

        static boolean visiteAutorisee(Player joueur, Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            if (ile == null) {
                return true;
            }
            SuperiorPlayer visiteur = SuperiorSkyblockAPI.getPlayer(joueur);
            if (visiteur == null) {
                return false;
            }
            if (ile.isMember(visiteur) || ile.isCoop(visiteur)) {
                return true;
            }
            return !ile.isLocked() && !ile.isBanned(visiteur);
        }

        static boolean membre(Player joueur, Location lieu) {
            Island ile = SuperiorSkyblockAPI.getIslandAt(lieu);
            if (ile == null) {
                return false;
            }
            SuperiorPlayer membre = SuperiorSkyblockAPI.getPlayer(joueur);
            return membre != null && ile.isMember(membre);
        }
    }
}
