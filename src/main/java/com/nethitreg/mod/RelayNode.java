package com.nethitreg.mod;

public class RelayNode {
    public String name;
    public String host;
    public int port;
    public String user;
    public String pass;
    public transient volatile long ping = -1L;

    public RelayNode(String name, String host, int port, String user, String pass) {
        this.name = name;
        this.host = host;
        this.port = port;
        this.user = user;
        this.pass = pass;
    }

    public boolean isDirect() {
        return host == null || host.trim().isEmpty();
    }
}