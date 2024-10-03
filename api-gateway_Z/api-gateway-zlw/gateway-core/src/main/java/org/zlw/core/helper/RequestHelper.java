package org.zlw.core.helper;

import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.*;
import org.apache.commons.lang3.StringUtils;
import org.zlw.common.config.*;
import org.zlw.common.constants.BasicConst;
import org.zlw.common.constants.GatewayConst;
import org.zlw.common.constants.GatewayProtocol;
import org.zlw.common.exception.ResponseException;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.request.GatewayRequest;

import java.net.InetSocketAddress;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.zlw.common.enums.ResponseCode.PATH_NO_MATCHED;


public class RequestHelper {

    public static GatewayContext doContext(FullHttpRequest request, ChannelHandlerContext ctx) {

        //	构建请求对象GatewayRequest
        GatewayRequest gateWayRequest = doRequest(request, ctx);
//        System.out.println("22222222222222222");
//        System.out.println(request);

//        1111端口
        //	根据请求对象里的uniqueId，获取资源服务信息(也就是服务定义信息)
        //todo 变成动态获取
//        ServiceDefinition serviceDefinition = ServiceDefinition.builder()
////                .serviceId("demo")
//                .serviceId(gateWayRequest.getUniquedId())
//                .enable(true)
//                .version("v1")
//                .patternPath("**")
//                .envType("dev")
//                .protocol(GatewayProtocol.HTTP)
//                .build();
//	根据请求对象里的uniqueId，获取资源服务信息(也就是服务定义信息)
        ServiceDefinition serviceDefinition = DynamicConfigManager.getInstance().getServiceDefinition(gateWayRequest.getUniqueId());


        //	根据请求对象获取服务定义对应的方法调用，然后获取对应的规则
        ServiceInvoker serviceInvoker = new HttpServiceInvoker();
        serviceInvoker.setInvokerPath(gateWayRequest.getPath());
        serviceInvoker.setTimeout(500);
        //todo	根据请求对象获取规则
        Rule rule = getRule(gateWayRequest,serviceDefinition.getServiceId());

        //	构建我们而定GateWayContext对象
        GatewayContext gatewayContext = new GatewayContext(
                serviceDefinition.getProtocol(),
                ctx,
                HttpUtil.isKeepAlive(request),
                gateWayRequest,
                rule,0);
//        System.out.println("66666666666666666");
//        System.out.println( gateWayRequest.getFinalUrl());
//        System.out.println( gatewayContext.getRequest().getFinalUrl());
//        端口1111

        //todo 后续服务发现做完，这里都要改成动态的,负载均衡--- 已经变成动态的了-》LoadBanlanceFilter
//        gatewayContext.getRequest().setModifyHost("127.0.0.1:8080");

        return gatewayContext;
    }

    /**
     *构建Request请求对象
     */
    private static GatewayRequest doRequest(FullHttpRequest fullHttpRequest, ChannelHandlerContext ctx) {

        HttpHeaders headers = fullHttpRequest.headers();
//        System.out.println("444444_full_headers_ GatewayRequest doRequest");
//        System.out.println(fullHttpRequest.headers());
        //	从header头获取必须要传入的关键属性 uniqueId
        String uniqueId = headers.get(GatewayConst.UNIQUE_ID);

        String host = headers.get(HttpHeaderNames.HOST);
        HttpMethod method = fullHttpRequest.method();
        String uri = fullHttpRequest.uri();
        String clientIp = getClientIp(ctx, fullHttpRequest);
        String contentType = HttpUtil.getMimeType(fullHttpRequest) == null ? null : HttpUtil.getMimeType(fullHttpRequest).toString();
        Charset charset = HttpUtil.getCharset(fullHttpRequest, StandardCharsets.UTF_8);

        GatewayRequest gatewayRequest = new GatewayRequest(uniqueId,
                charset,
                clientIp,
                host,
                uri,
                method,
                contentType,
                headers,
                fullHttpRequest);
//        System.out.println("3333333333GatewayRequest doRequest");
//        System.out.println(gatewayRequest.getFinalUrl());
//        System.out.println(gatewayRequest.);
//        http://localhost:1111/http-demo/ping
        return gatewayRequest;
    }

    /**
     * 获取客户端ip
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
     * 获取Rule对象，完成了规则和路径的匹配
     * @param gateWayRequest
     * @return
     */
    private  static Rule getRule(GatewayRequest gateWayRequest,String serviceId){
        String key = serviceId + "." + gateWayRequest.getPath();
        Rule rule = DynamicConfigManager.getInstance().getRuleByPath(key);//配置中心拿到

        if (rule != null){
            return rule;
        }
        //todo  请求前缀找到对应配置
        return DynamicConfigManager.getInstance().getRuleByServiceId(serviceId)
                .stream().filter(r -> gateWayRequest.getPath().startsWith(r.getPrefix()))
                .findAny().orElseThrow(()-> new ResponseException(PATH_NO_MATCHED));
    }
}



