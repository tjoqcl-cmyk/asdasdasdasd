package com.nethitreg.mod.mixin;

import com.nethitreg.mod.ModConfig;
import com.nethitreg.mod.RelayNode;
import io.netty.channel.Channel;
import io.netty.channel.ChannelOption;
import io.netty.handler.proxy.Socks5ProxyHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.InetSocketAddress;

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
            InetSocketAddress addr = new InetSocketAddress(node.host, node.port);
            Socks5ProxyHandler handler = (node.user != null && !node.user.isEmpty())
                ? new Socks5ProxyHandler(addr, node.user, node.pass)
                : new Socks5ProxyHandler(addr);
            ch.pipeline().addFirst("nethitreg_socks5", handler);
        }
    }
}