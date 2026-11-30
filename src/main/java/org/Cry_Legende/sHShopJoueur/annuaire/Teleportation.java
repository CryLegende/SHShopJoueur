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

    /** Bloc où les pieds ou la tête ne doivent pas arriver (il blesse, bloque ou emmène ailleurs). */
    public static boolean dangereux(org.bukkit.Material m) {
        return switch (m) {
            case FIRE, SOUL_FIRE, COBWEB, SWEET_BERRY_BUSH, POWDER_SNOW, NETHER_PORTAL, END_PORTAL, END_GATEWAY, WITHER_ROSE,
                 CAMPFIRE, SOUL_CAMPFIRE, POINTED_DRIPSTONE, LAVA, CACTUS -> true;
            default -> false;
        };
    }

    /** Sol où l'on ne pose pas les pieds. */
    public static boolean solDangereux(org.bukkit.Material m) {
        return switch (m) {
            case MAGMA_BLOCK, CACTUS, CAMPFIRE, SOUL_CAMPFIRE, POINTED_DRIPSTONE, SWEET_BERRY_BUSH -> true;
            default -> false;
        };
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
            refuser(joueur, "erreur.ile-fermee");
            return;
        }
        // le shop et les endroits d'arrivée possibles (jusqu'à 2 blocs autour) : leurs chunks, sans bloquer le serveur
        java.util.Set<Long> chunks = new java.util.HashSet<>();
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-2, 2}) {
                chunks.add(((long) ((shop.bloc().x() + dx) >> 4) << 32) | (((shop.bloc().z() + dz) >> 4) & 0xffffffffL));
            }
        }
        java.util.concurrent.CompletableFuture<?>[] charges = chunks.stream()
                .map(c -> monde.getChunkAtAsync((int) (c >> 32), (int) (long) c)).toArray(java.util.concurrent.CompletableFuture[]::new);
        java.util.concurrent.CompletableFuture.allOf(charges).whenComplete((rien, erreur) ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    if (!joueur.isOnline()) {
                        return;
                    }
                    if (erreur != null || shop.retire()) {
                        refuser(joueur, erreur != null ? "erreur.teleportation-ratee" : "erreur.coffre-disparu");
                        return;
                    }
                    if (!this.plugin.acces().peutVisiter(joueur, lieuShop)) {
                        refuser(joueur, "erreur.ile-fermee");
                        return;
                    }
                    Point p = devant(shop.bloc(), shop.face(), new Monde() {
                        @Override
                        public boolean passable(int x, int y, int z) {
                            Block b = monde.getBlockAt(x, y, z);
                            return b.isPassable() && !b.isLiquid() && !dangereux(b.getType());
                        }

                        @Override
                        public boolean solide(int x, int y, int z) {
                            org.bukkit.Material m = monde.getBlockAt(x, y, z).getType();
                            return m.isSolid() && !solDangereux(m);
                        }
                    });
                    if (p == null) {
                        refuser(joueur, "erreur.pas-de-place-devant");
                        return;
                    }
                    Location arrivee = new Location(monde, p.x(), p.y(), p.z(), p.yaw(), 10f);
                    joueur.teleportAsync(arrivee).whenComplete((ok, ex) -> this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                        if (ex != null || !Boolean.TRUE.equals(ok)) {
                            if (joueur.isOnline()) {
                                refuser(joueur, "erreur.teleportation-ratee");
                            }
                            return;
                        }
                        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> arrivee(joueur, shop, arrivee), 2L);
                    }));
                }));
    }

    /** Arrivé devant le shop (et toujours là) : son menu, ou « Mon shop » pour son propriétaire. */
    private void arrivee(Player joueur, Shop shop, Location arrivee) {
        if (!joueur.isOnline() || shop.retire() || !joueur.getWorld().equals(arrivee.getWorld())
                || joueur.getLocation().distanceSquared(arrivee) > 9 || !joueur.hasPermission(org.Cry_Legende.sHShopJoueur.Permissions.USE)) {
            return;
        }
        this.plugin.settings().sonNavigation().jouer(joueur);
        this.plugin.visites().arrivee(joueur, shop);
        if (joueur.getUniqueId().equals(shop.proprietaire())) {
            Block bloc = arrivee.getWorld().getBlockAt(shop.bloc().x(), shop.bloc().y(), shop.bloc().z());
            new org.Cry_Legende.sHShopJoueur.menus.MenuMonShop(this.plugin, joueur, shop, bloc).ouvrir(joueur);
        } else {
            new MenuBoutique(this.plugin, joueur, shop).ouvrir(joueur);
        }
    }

    private void refuser(Player joueur, String cle) {
        this.plugin.messages().envoyer(joueur, cle);
        this.plugin.settings().sonRefus().jouer(joueur);
    }
}
