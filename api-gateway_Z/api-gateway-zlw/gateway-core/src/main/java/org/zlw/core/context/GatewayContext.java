package org.zlw.core.context;

import io.netty.channel.ChannelHandlerContext;
import org.zlw.core.request.GatewayRequest;

/**
 * 网关上下文类
 */
public class GatewayContext extends BaseContext{
//请求体
    public GatewayRequest request;
    //响应体
    public GatewayResponse response;
    //规则
    public Rule rule;






    public GatewayContext(String protocol, ChannelHandlerContext nettyCtx, boolean keepAlice) {
        super(protocol, nettyCtx, keepAlice);
    }

}
