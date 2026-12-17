package com.nethitreg.mod.mixin;

import com.nethitreg.mod.ModConfig;
import com.nethitreg.mod.RelayNode;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;

@Mixin(targets = "net.minecraft.network.NetworkManager$5")
public abstract class MixinNetworkManagerChannel {

    @Inject(method = "initChannel", at = @At("HEAD"))
    private void nethitreg$onInitChannel(Channel ch, CallbackInfo ci) {
        if (ModConfig.state.qosPriority) {
            try {
                ch.config().setOption(ChannelOption.IP_TOS, 0x18);
                ch.config().setOption(ChannelOption.TCP_NODELAY, true);
            } catch (Exception ignored) {}
        }

        RelayNode node = ModConfig.getActiveNode();
        if (node != null && !node.isDirect()) {
            ch.pipeline().addFirst("nethitreg_socks5", new NativeSocks5Handler(
                new InetSocketAddress(node.host, node.port),
                node.user,
                node.pass
            ));
        }
    }

    private static final class NativeSocks5Handler extends ChannelDuplexHandler {
        private final InetSocketAddress proxyAddr;
        private final String user;
        private final String pass;
        private InetSocketAddress targetAddr;
        private ChannelPromise connectPromise;
        private int state = 0; // 0 = greeting, 1 = auth, 2 = connect

        NativeSocks5Handler(InetSocketAddress proxyAddr, String user, String pass) {
            this.proxyAddr = proxyAddr;
            this.user = (user == null) ? "" : user;
            this.pass = (pass == null) ? "" : pass;
        }

        @Override
        public void connect(ChannelHandlerContext ctx, SocketAddress remote, SocketAddress local, ChannelPromise promise) throws Exception {
            this.targetAddr = (InetSocketAddress) remote;
            this.connectPromise = promise;
            ctx.connect(proxyAddr, local, ctx.newPromise().addListener((ChannelFutureListener) f -> {
                if (!f.isSuccess()) {
                    promise.tryFailure(f.cause());
                    return;
                }
                boolean hasAuth = !user.isEmpty();
                ByteBuf buf = Unpooled.buffer(hasAuth ? 4 : 3);
                buf.writeByte(0x05); // SOCKS5
                if (hasAuth) {
                    buf.writeByte(0x02); // 2 methods: No-Auth & User/Pass
                    buf.writeByte(0x00);
                    buf.writeByte(0x02);
                } else {
                    buf.writeByte(0x01); // 1 method: No-Auth
                    buf.writeByte(0x00);
                }
                ctx.writeAndFlush(buf);
            }));
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            if (!(msg instanceof ByteBuf)) {
                ctx.fireChannelRead(msg);
                return;
            }
            ByteBuf in = (ByteBuf) msg;
            try {
                if (state == 0) {
                    if (in.readableBytes() < 2) return;
                    byte ver = in.readByte();
                    byte method = in.readByte();
                    if (ver != 0x05 || method == (byte) 0xFF) {
                        fail(ctx, "SOCKS5 handshake rejected");
                        return;
                    }
                    if (method == 0x02) {
                        state = 1;
                        byte[] u = user.getBytes(StandardCharsets.UTF_8);
                        byte[] p = pass.getBytes(StandardCharsets.UTF_8);
                        ByteBuf auth = Unpooled.buffer(3 + u.length + p.length);
                        auth.writeByte(0x01);
                        auth.writeByte(u.length);
                        auth.writeBytes(u);
                        auth.writeByte(p.length);
                        auth.writeBytes(p);
                        ctx.writeAndFlush(auth);
                    } else {
                        sendConnect(ctx);
                    }
                } else if (state == 1) {
                    if (in.readableBytes() < 2) return;
                    in.readByte();
                    if (in.readByte() != 0x00) {
                        fail(ctx, "SOCKS5 authentication failed");
                        return;
                    }
                    sendConnect(ctx);
                } else if (state == 2) {
                    if (in.readableBytes() < 4) return;
                    byte ver = in.readByte();
                    byte rep = in.readByte();
                    in.readByte(); // RSV
                    byte atyp = in.readByte();
                    int addrLen = (atyp == 0x01) ? 4 : (atyp == 0x04) ? 16 : (in.readUnsignedByte());
                    if (in.readableBytes() < addrLen + 2) return;
                    in.skipBytes(addrLen + 2);
                    if (ver != 0x05 || rep != 0x00) {
                        fail(ctx, "SOCKS5 connect error: " + rep);
                        return;
                    }
                    ctx.pipeline().remove(this);
                    connectPromise.trySuccess();
                    if (in.isReadable()) {
                        ctx.fireChannelRead(in.retain());
                    }
                }
            } finally {
                in.release();
            }
        }

        private void sendConnect(ChannelHandlerContext ctx) {
            state = 2;
            String host = targetAddr.getHostString();
            byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
            ByteBuf req = Unpooled.buffer(7 + hostBytes.length);
            req.writeByte(0x05); // VER
            req.writeByte(0x01); // CMD: CONNECT
            req.writeByte(0x00); // RSV
            req.writeByte(0x03); // ATYP: DOMAINNAME
            req.writeByte(hostBytes.length);
            req.writeBytes(hostBytes);
            req.writeShort(targetAddr.getPort());
            ctx.writeAndFlush(req);
        }

        private void fail(ChannelHandlerContext ctx, String reason) {
            connectPromise.tryFailure(new IllegalStateException(reason));
            ctx.close();
        }
    }
}
