package com.rede.wins.common;

import java.util.ArrayList;
import java.util.List;

public final class CommandReplyPayload {
    public String requestId;
    public String sender;
    public boolean success;
    public List<String> messages = new ArrayList<>();

    public CommandReplyPayload() {}
}
