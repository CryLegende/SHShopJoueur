package org.Cry_Legende.sHShopJoueur.etiquette;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

/**
 * Les éléments internes du serveur qu'il faut pour montrer une entité aux joueurs sans qu'elle existe dans le monde
 * (repris de SHItemSigns 2.0) : apparition (ajout + données en un paquet groupé), données seules (texte changé) et
 * retrait. Tout est cherché une fois par son nom Mojang ; s'il manque quelque chose, la construction échoue et les
 * étiquettes ne sont pas dessinées (les shops marchent quand même).
 */
final class Paquets {

    private final MethodHandle entityHandle;
    private final MethodHandle entityData;
    private final MethodHandle nonDefaultValues;
    private final MethodHandle entityType;
    private final MethodHandle newAddEntity;
    private final MethodHandle newSetData;
    private final MethodHandle newBundle;
    private final MethodHandle newRemove;
    private final MethodHandle playerHandle;
    private final MethodHandle connection;
    private final MethodHandle send;
    private final Object noMotion;

    Paquets() throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        String craftBukkit = Bukkit.getServer().getClass().getPackageName();

        Method handle = Class.forName(craftBukkit + ".entity.CraftEntity").getMethod("getHandle");
        Class<?> entity = handle.getReturnType();
        this.entityHandle = lookup.unreflect(handle);
        Method data = entity.getMethod("getEntityData");
        this.entityData = lookup.unreflect(data);
        this.nonDefaultValues = lookup.unreflect(data.getReturnType().getMethod("getNonDefaultValues"));
        Method type = entity.getMethod("getType");
        this.entityType = lookup.unreflect(type);

        Class<?> vec3 = Class.forName("net.minecraft.world.phys.Vec3");
        this.noMotion = vec3.getField("ZERO").get(null);

        String packets = "net.minecraft.network.protocol.game.";
        this.newAddEntity = lookup.findConstructor(Class.forName(packets + "ClientboundAddEntityPacket"),
                MethodType.methodType(void.class, int.class, UUID.class, double.class, double.class, double.class,
                        float.class, float.class, type.getReturnType(), int.class, vec3, double.class));
        this.newSetData = lookup.findConstructor(Class.forName(packets + "ClientboundSetEntityDataPacket"),
                MethodType.methodType(void.class, int.class, List.class));
        this.newBundle = lookup.findConstructor(Class.forName(packets + "ClientboundBundlePacket"),
                MethodType.methodType(void.class, Iterable.class));
        this.newRemove = lookup.findConstructor(Class.forName(packets + "ClientboundRemoveEntitiesPacket"),
                MethodType.methodType(void.class, int[].class));

        Method player = Class.forName(craftBukkit + ".entity.CraftPlayer").getMethod("getHandle");
        Field connectionField = player.getReturnType().getField("connection");
        this.playerHandle = lookup.unreflect(player);
        this.connection = lookup.unreflectGetter(connectionField);
        this.send = lookup.unreflect(connectionField.getType().getMethod("send",
                Class.forName("net.minecraft.network.protocol.Packet")));
    }

    /** Apparition d'une entité construite mais jamais ajoutée au monde, sous le numéro et l'UUID donnés. */
    Object apparition(Entity entite, int id, UUID uuid, double x, double y, double z, float yaw, float pitch) {
        try {
            Object handle = this.entityHandle.invoke(entite);
            List<?> valeurs = (List<?>) this.nonDefaultValues.invoke(this.entityData.invoke(handle));
            Object ajout = this.newAddEntity.invoke(id, uuid, x, y, z, pitch, yaw, this.entityType.invoke(handle), 0,
                    this.noMotion, 0.0);
            if (valeurs == null || valeurs.isEmpty()) {
                return ajout;
            }
            return this.newBundle.invoke(List.of(ajout, this.newSetData.invoke(id, valeurs)));
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Toutes les données d'une entité construite, pour l'entité déjà montrée sous ce numéro (texte changé). */
    Object donnees(Entity entite, int id) {
        try {
            List<?> valeurs = (List<?>) this.nonDefaultValues.invoke(this.entityData.invoke(this.entityHandle.invoke(entite)));
            return this.newSetData.invoke(id, valeurs == null ? List.of() : valeurs);
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    Object retrait(int id) {
        try {
            return this.newRemove.invoke(new int[]{id});
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    /** Envoie un paquet au joueur (sans effet s'il n'est plus connecté). */
    void envoyer(Player joueur, Object paquet) {
        try {
            Object connexion = this.connection.invoke(this.playerHandle.invoke(joueur));
            if (connexion != null) {
                this.send.invoke(connexion, paquet);
            }
        } catch (Throwable e) {
            throw echec(e);
        }
    }

    private static RuntimeException echec(Throwable e) {
        if (e instanceof RuntimeException runtime) {
            return runtime;
        }
        if (e instanceof Error error) {
            throw error;
        }
        return new IllegalStateException(e);
    }
}
