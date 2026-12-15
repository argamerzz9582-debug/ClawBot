package com.clawbot.ai.baselib.shizuku;

interface IClawBotPrivilegedUserService {

    void destroy() = 16777114;

    String execute(String requestJson) = 1;

    oneway void cancel(String requestId) = 2;
}
