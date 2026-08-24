package com.rede.wins.common;

import java.util.ArrayList;
import java.util.List;

public final class CommandPayload {
    public String requestId;
    public String sender;
    public boolean console;
    public String permissionContext;
    public List<String> args = new ArrayList<>();

    public CommandPayload() {}
}
