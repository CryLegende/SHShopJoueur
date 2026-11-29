package org.Cry_Legende.sHShopJoueur.annuaire;

import org.Cry_Legende.sHShopJoueur.SHShopJoueur;
import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.menus.MenuBoutique;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * Envoyer un joueur devant un shop (« Shops joueurs », « Achat et vente rapides ») : un endroit sûr devant la face
 * (pieds et tête libres, sol solide, deux blocs puis un bloc devant, à hauteur du coffre ou du sol en dessous), sinon
 * sur un côté ; jamais un endroit inventé. Une île fermée aux visiteurs ou qui a banni le joueur refuse. À l'arrivée,
 * le menu du shop s'ouvre.
 */
public final class Teleportation {

    /** Endroit d'arrivée, tourné vers le coffre. */
    public record Point(double x, double y, double z, float yaw) {
    }

    /** Ce qu'il faut savoir des blocs autour du shop. */
    public interface Monde {
        boolean passable(int x, int y, int z);

        boolean solide(int x, int y, int z);
    }

    private static final int[] HAUTEURS = {0, -1, -2, 1};

    private final SHShopJoueur plugin;

    public Teleportation(SHShopJoueur plugin) {
        this.plugin = plugin;
    }

    public static Point devant(CleBloc bloc, BlockFace face, Monde monde) {
        BlockFace f = face == null ? BlockFace.SOUTH : face;
        for (int distance : new int[]{2, 1}) {
            Point p = essayer(bloc, f.getModX() * distance, f.getModZ() * distance, monde);
            if (p != null) {
                return p;
            }
        }
        for (BlockFace cote : List.of(gauche(f), gauche(f).getOppositeFace())) {
            Point p = essayer(bloc, cote.getModX(), cote.getModZ(), monde);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    private static Point essayer(CleBloc bloc, int dx, int dz, Monde monde) {
        int x = bloc.x() + dx;
        int z = bloc.z() + dz;
        for (int dy : HAUTEURS) {
            int y = bloc.y() + dy;
            if (monde.passable(x, y, z) && monde.passable(x, y + 1, z) && monde.solide(x, y - 1, z)) {
                double px = x + 0.5;
                double pz = z + 0.5;
                float yaw = (float) Math.toDegrees(Math.atan2(-(bloc.x() + 0.5 - px), bloc.z() + 0.5 - pz));
                return new Point(px, y, pz, yaw < 0 ? yaw + 360f : yaw);
            }
        }
        return null;
    }

    private static BlockFace gauche(BlockFace f) {
        return switch (f) {
            case NORTH -> BlockFace.WEST;
            case WEST -> BlockFace.SOUTH;
            case EAST -> BlockFace.NORTH;
            default -> BlockFace.EAST;
        };
    }

    /** Envoie le joueur devant le shop puis ouvre son menu ; un refus est dit au joueur. */
    public void envoyer(Player joueur, Shop shop) {
        World monde = this.plugin.getServer().getWorld(shop.bloc().monde());
        if (monde == null || shop.retire()) {
            this.plugin.messages().envoyer(joueur, "erreur.coffre-disparu");
            return;
        }
        Location lieuShop = new Location(monde, shop.bloc().x(), shop.bloc().y(), shop.bloc().z());
        if (!this.plugin.acces().peutVisiter(joueur, lieuShop)) {
            this.plugin.messages().envoyer(joueur, "erreur.ile-fermee");
            this.plugin.settings().sonRefus().jouer(joueur);
            return;
        }
        monde.getChunkAtAsync(shop.bloc().x() >> 4, shop.bloc().z() >> 4).thenAccept(chunk ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    Point p = devant(shop.bloc(), shop.face(), new Monde() {
                        @Override
                        public boolean passable(int x, int y, int z) {
                            Block b = monde.getBlockAt(x, y, z);
                            return b.isPassable() && !b.isLiquid();
                        }

                        @Override
                        public boolean solide(int x, int y, int z) {
                            return monde.getBlockAt(x, y, z).getType().isSolid();
                        }
                    });
                    if (p == null) {
                        this.plugin.messages().envoyer(joueur, "erreur.pas-de-place-devant");
                        this.plugin.settings().sonRefus().jouer(joueur);
                        return;
                    }
                    joueur.teleportAsync(new Location(monde, p.x(), p.y(), p.z(), p.yaw(), 10f)).thenAccept(ok -> {
                        if (ok) {
                            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> {
                                if (joueur.isOnline() && !shop.retire()) {
                                    this.plugin.settings().sonNavigation().jouer(joueur);
                                    new MenuBoutique(this.plugin, joueur, shop).ouvrir(joueur);
                                }
                            }, 2L);
                        }
                    });
                }));
    }
}
