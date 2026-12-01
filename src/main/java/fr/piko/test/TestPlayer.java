package fr.piko.test;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Un joueur de test qui n'est pas un faux joueur (le mod refuse certaines actions aux machines, qui en sont). Il n'est pas
 * dans la liste des joueurs du serveur ; ce qu'on lui envoie reste dans une connexion jamais ouverte. Par defaut il n'est pas
 * non plus dans le niveau : {@link #joined} l'y fait entrer, pour le code qui cherche les joueurs presents.
 */
final class TestPlayer extends ServerPlayer {
    TestPlayer(ServerLevel level, String name) {
        super(level.getServer(), level, new GameProfile(UUID.randomUUID(), name), ClientInformation.createDefault());
        connection = new Listener(level.getServer(), this);
    }

    /**
     * La connexion du joueur de test. Les paquets de mod (charge utile personnalisee) sont jetes : NeoForge verifie qu'un tel paquet a son
     * canal sur la connexion, et celle-ci, jamais ouverte, n'a pas de canal (elle planterait le serveur). Curios en envoie un a chaque
     * joueur qui entre dans un niveau ({@code -Ppiko.curios=true}). Les autres paquets restent dans la connexion jamais ouverte.
     */
    private static final class Listener extends ServerGamePacketListenerImpl {
        Listener(net.minecraft.server.MinecraftServer server, ServerPlayer player) {
            super(server, new Unopened(), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override
        public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
            if (!(packet instanceof ClientboundCustomPayloadPacket)) {
                super.send(packet, listener);
            }
        }
    }

    /**
     * Un joueur de test entre dans le niveau : {@code level.players()} et {@code getPlayerByUUID} le voient, et le niveau le
     * met a jour a chaque tick (sans le mouvement, qui passe par la connexion). Le test doit le retirer par {@link #leave()},
     * meme quand il echoue, pour ne pas le laisser aux tests suivants.
     */
    static TestPlayer joined(ServerLevel level, String name) {
        TestPlayer player = new TestPlayer(level, name);
        level.addNewPlayer(player);
        return player;
    }

    /**
     * Un joueur qui arrive est invulnerable 60 ticks ({@code spawnInvulnerableTime}, prive dans {@link ServerPlayer}), sauf aux degats
     * qui passent l'invulnerabilite (le vide), et un coup recu en pose un autre de 20 ticks ({@code invulnerableTime}) ; seul son tick
     * les fait descendre. On lui fait passer 61 ticks pour qu'un test puisse le frapper tout de suite, et de nouveau : le niveau ne
     * fait tiquer que les joueurs entres par {@link #joined}, un tick a la fois.
     */
    void settle() {
        for (int i = 0; i < 61; i++) {
            tick();
        }
    }

    /**
     * Leve l'objet tenu dans {@code hand} (un bouclier) et le tient 5 ticks, ce qu'il faut pour parer : le niveau ne fait pas avancer
     * l'usage d'un objet du joueur de test (seul le tick de sa connexion le ferait).
     */
    void raiseShield(net.minecraft.world.InteractionHand hand) {
        startUsingItem(hand);
        for (int i = 0; i < 5; i++) {
            updateUsingItem(getUseItem());
        }
    }

    /** Retire du niveau un joueur entre par {@link #joined}. */
    void leave() {
        if (!isRemoved()) {
            serverLevel().removePlayerImmediately(this, RemovalReason.DISCARDED);
        }
    }

    private static final class Unopened extends Connection {
        Unopened() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override
        public void setListenerForServerboundHandshake(PacketListener listener) {}
    }
}
