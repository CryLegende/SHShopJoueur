package org.Cry_Legende.sHShopJoueur.migration;

import org.Cry_Legende.sHShopJoueur.boutique.CleBloc;
import org.Cry_Legende.sHShopJoueur.boutique.Shop;
import org.Cry_Legende.sHShopJoueur.coffre.Blocs;
import org.Cry_Legende.sHShopJoueur.coffre.CoffreBoutique;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Painting;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Un ancien shop ChestShop devient un Coffre boutique comme ceux qu'on pose : un coffre simple dont l'avant est là où
 * était sa pancarte, marqué comme un Coffre boutique posé. L'autre moitié d'un coffre double disparaît, un tonneau ou un
 * coffre piégé devient un coffre. Ce qui tenait sur un bloc retiré ou changé (cadre, pancarte, torche, bouton...) est
 * ramassé pour les objets à récupérer du propriétaire, et un entonnoir qui ne touche plus le shop est signalé.
 */
public final class Forme {

    private static final BlockFace[] COTES = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST,
            BlockFace.WEST};

    /**
     * Ce qu'a donné la mise en forme : objets de ce qui ne tenait plus, leurs traces (cadre « e:identifiant », bloc
     * « b:x,y,z,matériau ») à noter avec eux, et un entonnoir de l'autre moitié détaché.
     */
    public record Resultat(List<ItemStack> objets, List<String> traces, boolean entonnoirDetache) {
    }

    private Forme() {
    }

    /**
     * Avant du coffre gardé, la pancarte à (dx, dy, dz) de lui : tourné vers elle quand elle est à côté de lui, sinon (au-
     * dessus, en dessous) dans le sens où elle se lisait.
     *
     * @param murale   sens d'une pancarte accrochée (ou null)
     * @param rotation sens d'une pancarte au sol (ou null)
     * @param avant    avant actuel du coffre ou du tonneau (ou null)
     */
    public static BlockFace devant(int dx, int dy, int dz, BlockFace murale, BlockFace rotation, BlockFace avant) {
        if (dy == 0 && Math.abs(dx) + Math.abs(dz) == 1) {
            return dx == 1 ? BlockFace.EAST : dx == -1 ? BlockFace.WEST : dz == 1 ? BlockFace.SOUTH : BlockFace.NORTH;
        }
        if (cardinale(murale)) {
            return murale;
        }
        if (rotation != null && rotation != BlockFace.UP && rotation != BlockFace.DOWN && rotation != BlockFace.SELF) {
            return Math.abs(rotation.getModZ()) >= Math.abs(rotation.getModX())
                    ? (rotation.getModZ() < 0 ? BlockFace.NORTH : BlockFace.SOUTH)
                    : (rotation.getModX() < 0 ? BlockFace.WEST : BlockFace.EAST);
        }
        return cardinale(avant) ? avant : BlockFace.SOUTH;
    }

    /**
     * La moitié gardée : celle où la pancarte est accrochée (contre : du panneau vers ce qui le porte), sinon celle qu'elle
     * touche, sinon la première.
     */
    public static CleBloc principal(CleBloc pancarte, BlockFace contre, List<CleBloc> moities) {
        if (contre != null) {
            CleBloc support = new CleBloc(pancarte.monde(), pancarte.x() + contre.getModX(), pancarte.y() + contre.getModY(),
                    pancarte.z() + contre.getModZ());
            if (moities.contains(support)) {
                return support;
            }
        }
        for (CleBloc moitie : moities) {
            if (moitie.monde().equals(pancarte.monde()) && Math.abs(moitie.x() - pancarte.x()) + Math.abs(moitie.y() - pancarte.y())
                    + Math.abs(moitie.z() - pancarte.z()) == 1) {
                return moitie;
            }
        }
        return moities.getFirst();
    }

    /**
     * Le bloc à la place de l'autre moitié est encore l'ancienne moitié : un coffre (ou coffre piégé) collé au coffre
     * gardé (versGarde : de cette place vers lui). Un coffre simple, un entonnoir, un tonneau posés depuis ne le sont pas.
     */
    public static boolean ancienneMoitie(Material type, BlockFace devant, Chest.Type cote, BlockFace versGarde) {
        return (type == Material.CHEST || type == Material.TRAPPED_CHEST) && devant != null && cote != null
                && cote != Chest.Type.SINGLE && Blocs.autreMoitie(devant, cote) == versGarde;
    }

    static boolean ancienneMoitie(Block place, Block garde) {
        if (!(place.getBlockData() instanceof Chest coffre)) {
            return false;
        }
        BlockFace versGarde = place.getFace(garde);
        return versGarde != null && ancienneMoitie(place.getType(), coffre.getFacing(), coffre.getType(), versGarde);
    }

    static Block principal(Block pancarte, List<Block> moities) {
        BlockFace contre = pancarte.getBlockData() instanceof Directional murale ? murale.getFacing().getOppositeFace() : null;
        CleBloc choisi = principal(CleBloc.de(pancarte), contre, moities.stream().map(CleBloc::de).toList());
        return moities.stream().filter(b -> CleBloc.de(b).equals(choisi)).findFirst().orElse(moities.getFirst());
    }

    static BlockFace devant(Block pancarte, Block coffre) {
        BlockData donnees = pancarte.getBlockData();
        BlockFace murale = donnees instanceof Directional d ? d.getFacing() : null;
        BlockFace rotation = donnees instanceof Rotatable r ? r.getRotation() : null;
        BlockFace avant = coffre.getBlockData() instanceof Directional d ? d.getFacing() : null;
        return devant(pancarte.getX() - coffre.getX(), pancarte.getY() - coffre.getY(), pancarte.getZ() - coffre.getZ(), murale,
                rotation, avant);
    }

    /**
     * Sur le fil du serveur, blocs déjà vidés : le bloc gardé (s'il porte encore un conteneur) devient un coffre simple tourné
     * vers devant et marqué du shop, l'autre moitié (si donnée : conteneur vidé, ou place déjà vide) disparaît. Ce qui
     * tenait grâce à eux et ne tient plus est ramassé (pas un décor qui flottait déjà), sauf ce qui a déjà été rendu
     * (dejaRendus : traces notées en base, revenu avec le monde après un arrêt brutal), qui est seulement retiré.
     */
    static Resultat appliquer(Block garde, Block autre, BlockFace devant, Shop shop, Set<String> dejaRendus) {
        List<ItemStack> objets = new ArrayList<>();
        List<String> traces = new ArrayList<>();
        boolean entonnoir = autre != null && Blocs.porteShop(autre.getType()) && entonnoirContre(autre);
        boolean autreSeRetire = autre != null && (Blocs.porteShop(autre.getType()) || autre.getType().isAir());
        boolean gardeSeForme = Blocs.porteShop(garde.getType());
        Set<Block> autour = new LinkedHashSet<>();
        for (BlockFace cote : COTES) {
            if (autreSeRetire) {
                autour.add(autre.getRelative(cote));
            }
            if (gardeSeForme) {
                autour.add(garde.getRelative(cote));
            }
        }
        autour.remove(garde);
        // ce qui tenait avant : seul ce qui ne tient plus à cause de la reprise est ramassé
        Set<Block> tenaient = new java.util.HashSet<>();
        for (Block voisin : autour) {
            if (!voisin.getType().isAir() && voisin.getBlockData().isSupported(voisin)) {
                tenaient.add(voisin);
            }
        }
        if (autreSeRetire) {
            accroches(autre, dejaRendus, objets, traces);
            if (!autre.getType().isAir()) {
                autre.setType(Material.AIR, false);
            }
        }
        if (gardeSeForme) {
            Chest coffre = (Chest) Material.CHEST.createBlockData();
            coffre.setFacing(devant);
            coffre.setType(Chest.Type.SINGLE);
            coffre.setWaterlogged(garde.getBlockData() instanceof Waterlogged eau && eau.isWaterlogged());
            if (!garde.getBlockData().equals(coffre)) {
                garde.setBlockData(coffre, false);
            }
            CoffreBoutique.marquerBloc(garde, shop.niveau(), shop.proprietaire());
            CoffreBoutique.lierShop(garde, shop.id());
        }
        // un tonneau devenu coffre n'a plus de faces pleines, une moitié retirée ne porte plus rien
        for (Block voisin : autour) {
            if (voisin.getType().isAir() || Blocs.porteShop(voisin.getType())) {
                continue;
            }
            String trace = trace(voisin);
            if (dejaRendus.contains(trace)) {
                // déjà rendu, revenu avec le monde
                voisin.setType(Material.AIR, false);
            } else if (tenaient.contains(voisin) && !voisin.getBlockData().isSupported(voisin)) {
                objets.addAll(voisin.getDrops());
                traces.add(trace);
                voisin.setType(Material.AIR, false);
            }
        }
        return new Resultat(objets, traces, entonnoir);
    }

    private static String trace(Block bloc) {
        return "b:" + bloc.getX() + "," + bloc.getY() + "," + bloc.getZ() + "," + bloc.getType().name();
    }

    /**
     * Reprise défaite après un arrêt brutal : ce qui tenait sur le coffre et a déjà été rendu (traces) est revenu avec le
     * monde ; il est retiré sans être rendu, les objets à récupérer restent. Chunks déjà chargés.
     */
    static void retirerRendus(org.bukkit.World monde, Set<String> traces) {
        for (String trace : traces) {
            try {
                if (trace.startsWith("e:")) {
                    Entity entite = monde.getEntity(java.util.UUID.fromString(trace.substring(2)));
                    if (entite instanceof Hanging) {
                        entite.remove();
                    }
                } else if (trace.startsWith("b:")) {
                    String[] p = trace.substring(2).split(",");
                    Block bloc = monde.getBlockAt(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                    if (bloc.getType().name().equals(p[3])) {
                        bloc.setType(Material.AIR, false);
                    }
                }
            } catch (RuntimeException e) {
                // trace illisible : rien n'est retiré
            }
        }
    }

    /** Un entonnoir prenait dans cette moitié (dessous) ou y versait (dessus, côtés tournés vers elle). */
    static boolean entonnoirContre(Block moitie) {
        if (moitie.getRelative(BlockFace.DOWN).getType() == Material.HOPPER) {
            return true;
        }
        for (BlockFace cote : new BlockFace[]{BlockFace.UP, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block voisin = moitie.getRelative(cote);
            if (voisin.getType() == Material.HOPPER && voisin.getBlockData() instanceof Directional d
                    && d.getFacing() == cote.getOppositeFace()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Cadres et tableaux accrochés à ce bloc : retirés, rendus comme objets (avec ce que montre un cadre) sauf s'ils l'ont
     * déjà été (même identifiant).
     */
    private static void accroches(Block bloc, Set<String> dejaRendus, List<ItemStack> objets, List<String> traces) {
        for (Entity entite : bloc.getWorld().getNearbyEntities(BoundingBox.of(bloc).expand(0.5), e -> e instanceof Hanging)) {
            Hanging accroche = (Hanging) entite;
            if (!entite.getLocation().getBlock().getRelative(accroche.getAttachedFace()).equals(bloc)
                    || !(accroche instanceof ItemFrame || accroche instanceof Painting)) {
                continue;
            }
            String trace = "e:" + entite.getUniqueId();
            if (!dejaRendus.contains(trace)) {
                if (accroche instanceof ItemFrame cadre) {
                    if (!cadre.getItem().isEmpty()) {
                        objets.add(cadre.getItem().clone());
                    }
                    objets.add(ItemStack.of(cadre instanceof GlowItemFrame ? Material.GLOW_ITEM_FRAME : Material.ITEM_FRAME));
                } else {
                    objets.add(ItemStack.of(Material.PAINTING));
                }
                traces.add(trace);
            }
            entite.remove();
        }
    }

    private static boolean cardinale(BlockFace face) {
        return face == BlockFace.NORTH || face == BlockFace.SOUTH || face == BlockFace.EAST || face == BlockFace.WEST;
    }
}
