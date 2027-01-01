package org.zlw.core.helper;

import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.*;
import org.apache.commons.lang3.StringUtils;
import org.zlw.common.config.*;
import org.zlw.common.constants.BasicConst;
import org.zlw.common.constants.GatewayConst;
import org.zlw.common.exception.ResponseException;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.request.GatewayRequest;

import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.zlw.common.enums.ResponseCode.PATH_NO_MATCHED;
import static org.zlw.common.enums.ResponseCode.REQUEST_PARSE_ERROR;
import static org.zlw.common.enums.ResponseCode.SERVICE_DEFINITION_NOT_FOUND;

/**
 * 请求辅助类：负责把 Netty 收到的 FullHttpRequest 构建成网关上下文
 */
public class RequestHelper {

    /**
     * 构建 GatewayContext：解析请求头 uniqueId，定位服务定义与匹配路由规则
     */
    public static GatewayContext doContext(FullHttpRequest request, ChannelHandlerContext ctx) {

        // 构建请求对象 GatewayRequest
        GatewayRequest gateWayRequest = doRequest(request, ctx);

        // 请求头必须携带 uniqueId（格式：服务ID:版本），否则快速失败返回 400
        if (StringUtils.isBlank(gateWayRequest.getUniqueId())) {
            throw new ResponseException(REQUEST_PARSE_ERROR);
        }

        // 根据请求头中的 uniqueId 从动态配置管理器获取服务定义信息
        ServiceDefinition serviceDefinition = DynamicConfigManager.getInstance()
                .getServiceDefinition(gateWayRequest.getUniqueId());
        // 服务未注册/未启动时返回 404
        if (serviceDefinition == null) {
            throw new ResponseException(SERVICE_DEFINITION_NOT_FOUND);
        }

        // 根据 uniqueId 对应的服务ID匹配路由规则
        Rule rule = getRule(gateWayRequest, serviceDefinition.getServiceId());

        // 构建 GatewayContext 对象
        return new GatewayContext(
                serviceDefinition.getProtocol(),
                ctx,
                HttpUtil.isKeepAlive(request),
                gateWayRequest,
                rule, 0);
    }

    /**
     * 构建 GatewayRequest 请求对象
     */
    private static GatewayRequest doRequest(FullHttpRequest fullHttpRequest, ChannelHandlerContext ctx) {

        HttpHeaders headers = fullHttpRequest.headers();
        // 从请求头获取必须传入的关键属性 uniqueId（如 backend-http-server:1.0.0）
        String uniqueId = headers.get(GatewayConst.UNIQUE_ID);

        String host = headers.get(HttpHeaderNames.HOST);
        HttpMethod method = fullHttpRequest.method();
        String uri = fullHttpRequest.uri();
        String clientIp = getClientIp(ctx, fullHttpRequest);
        String contentType = HttpUtil.getMimeType(fullHttpRequest) == null
                ? null : HttpUtil.getMimeType(fullHttpRequest).toString();
        Charset charset = HttpUtil.getCharset(fullHttpRequest, StandardCharsets.UTF_8);

        return new GatewayRequest(uniqueId, charset, clientIp, host, uri, method,
                contentType, headers, fullHttpRequest);
    }

    /**
     * 获取客户端真实 IP：优先取 X-Forwarded-For 第一段，否则取连接的远端地址
     */
    private static String getClientIp(ChannelHandlerContext ctx, FullHttpRequest request) {
        String xForwardedValue = request.headers().get(BasicConst.HTTP_FORWARD_SEPARATOR);

        String clientIp = null;
        if(StringUtils.isNotEmpty(xForwardedValue)) {
            List<String> values = Arrays.asList(xForwardedValue.split(", "));
            if(values.size() >= 1 && StringUtils.isNotBlank(values.get(0))) {
                clientIp = values.get(0);
            }
        }
        if(clientIp == null) {
            InetSocketAddress inetSocketAddress = (InetSocketAddress)ctx.channel().remoteAddress();
            clientIp = inetSocketAddress.getAddress().getHostAddress();
        }
        return clientIp;
    }

    /**
     * 匹配路由规则：先按 "服务ID.路径" 精确匹配，再按服务ID下的前缀规则匹配
     */
    private static Rule getRule(GatewayRequest gateWayRequest, String serviceId){
        String key = serviceId + "." + gateWayRequest.getPath();
        Rule rule = DynamicConfigManager.getInstance().getRuleByPath(key);

        if (rule != null){
            return rule;
        }
        // 按请求前缀匹配规则，未匹配到则快速失败
        return DynamicConfigManager.getInstance().getRuleByServiceId(serviceId)
                .stream().filter(r -> gateWayRequest.getPath().startsWith(r.getPrefix()))
                .findAny().orElseThrow(()-> new ResponseException(PATH_NO_MATCHED));
    }
}
