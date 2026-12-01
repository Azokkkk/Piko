package fr.piko.network;

import fr.piko.Piko;
import fr.piko.stellaria.boss.star.StarMoves;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : un coup d'attraction, un petit vecteur horizontal envoye a chaque tick de tirage a chaque joueur tire : la gravite de
 * l'Etoile mourante (vers elle) et l'attraction du Devoreur d'etoiles (vers le centre du Puits). Le client l'ajoute a sa propre vitesse
 * ({@link #apply}) sans jamais toucher a y : un paquet de mouvement du serveur remplacerait toute la vitesse du client (sauts, chutes,
 * course).
 */
public record StarPullPayload(double dx, double dz) implements CustomPacketPayload {
    public static final Type<StarPullPayload> TYPE = new Type<>(Piko.id("star_pull"));
    public static final StreamCodec<ByteBuf, StarPullPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, StarPullPayload::dx,
            ByteBufCodecs.DOUBLE, StarPullPayload::dz,
            StarPullPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * La vitesse apres le coup : la vitesse horizontale plus ({@code dx}, {@code dz}), y inchange. La vitesse horizontale est plafonnee au
     * plus grand de trois : {@link StarMoves#GRAVITY_MAX_SPEED} (0,3), la vitesse d'avant (un joueur deja plus vite n'est pas ralenti) et
     * la force du coup lui-meme. Ce dernier est la pour la singularite du Devoreur, qui tire de 0,475 par tick (0,2375 avec l'ancre
     * d'eternite) : plafonnee a 0,3, elle mettrait le meme temps avec ou sans l'ancre, et jamais les 2 s environ du bord a l'horizon.
     * L'Etoile n'y voit rien : son coup, 0,08, est sous 0,3.
     */
    public static Vec3 apply(Vec3 velocity, double dx, double dz) {
        double x = velocity.x + dx;
        double z = velocity.z + dz;
        double speed = Math.sqrt(x * x + z * z);
        double limit = Math.max(StarMoves.GRAVITY_MAX_SPEED,
                Math.max(Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z), Math.sqrt(dx * dx + dz * dz)));
        if (speed > limit) {
            x *= limit / speed;
            z *= limit / speed;
        }
        return new Vec3(x, velocity.y, z);
    }

    public static void handle(StarPullPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.starPull(payload));
    }
}
