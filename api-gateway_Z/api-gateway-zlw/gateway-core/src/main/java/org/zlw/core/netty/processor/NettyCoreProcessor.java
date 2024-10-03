package org.zlw.core.netty.processor;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;
import org.asynchttpclient.Request;
import org.asynchttpclient.Response;
import org.zlw.common.enums.ResponseCode;
import org.zlw.common.exception.BaseException;
import org.zlw.common.exception.ConnectException;
import org.zlw.common.exception.ResponseException;
import org.zlw.core.ConfigLoader;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.context.HttpRequestWrapper;
import org.zlw.core.filter.FilterFactory;
import org.zlw.core.filter.GatewayFilterChainFactory;
import org.zlw.core.helper.AsyncHttpHelper;
import org.zlw.core.helper.RequestHelper;
import org.zlw.core.helper.ResponseHelper;
import org.zlw.core.response.GatewayResponse;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

@Slf4j
public class NettyCoreProcessor implements NettyProcessor {
    // 过滤器工厂初始化，加载过滤器
    private FilterFactory filterFactory = GatewayFilterChainFactory.getInstance();

    /**
     * http请求从这里进入
     * @param wrapper
     */
    @Override
    public void process(HttpRequestWrapper wrapper) {
        FullHttpRequest request = wrapper.getRequest();
        ChannelHandlerContext ctx = wrapper.getCtx();

        try {
            //构建上下文
            GatewayContext gatewayContext = RequestHelper.doContext(request, ctx);
            //  todo 执行过滤器逻辑   这里直接进行route函数
            filterFactory.buildFilterChain(gatewayContext).doFilter(gatewayContext);
        } catch (BaseException e) {
            log.error("process error {} {}", e.getCode().getCode(), e.getCode().getMessage());
            FullHttpResponse httpResponse = ResponseHelper.getHttpResponse(e.getCode());
            doWriteAndRelease(ctx, request, httpResponse);
        } catch (Throwable t) {
            log.error("process unkown error", t);
            FullHttpResponse httpResponse = ResponseHelper.getHttpResponse(ResponseCode.INTERNAL_ERROR);
            doWriteAndRelease(ctx, request, httpResponse);
        }

    }

    @Override
    public void start() {

    }

    @Override
    public void shutDown() {

    }

    private void doWriteAndRelease(ChannelHandlerContext ctx, FullHttpRequest request, FullHttpResponse httpResponse) {
//        System.out.println("dd4");
        ctx.writeAndFlush(httpResponse)
                .addListener(ChannelFutureListener.CLOSE); //释放资源后关闭channel
        ReferenceCountUtil.release(request);
    }


//    private void route(GatewayContext gatewayContext) {
//        Request request = gatewayContext.getRequest().build();
//        CompletableFuture<Response> future = AsyncHttpHelper.getInstance().executeRequest(request);
//
//        boolean whenComplete = ConfigLoader.getConfig().isWhenComplete();
//        System.out.println("route");
//        System.out.println(request);
//        System.out.println("route_request");
//        if (whenComplete) {
//            future.whenComplete((response, throwable) -> {
//                complete(request, response, throwable, gatewayContext);
//            });
//        } else {
//            future.whenCompleteAsync((response, throwable) -> {
//                complete(request, response, throwable, gatewayContext);
//            });
//        }
//    }

//    private void complete(Request request,
//                          Response response,
//                          Throwable throwable,
//                          GatewayContext gatewayContext) {
//        gatewayContext.releaseRequest();
//
//        try {
//            if (Objects.nonNull(throwable)) {
//                String url = request.getUrl();
//
//
//                if (throwable instanceof TimeoutException) {
//                    log.warn("complete time out {}", url);
//                    gatewayContext.setThrowable(new ResponseException(ResponseCode.REQUEST_TIMEOUT));
//                } else {
//                    gatewayContext.setThrowable(new ConnectException(throwable,
//                            gatewayContext.getUniqueId(),
//                            url, ResponseCode.HTTP_RESPONSE_ERROR));
//                }
//            } else {System.out.println("777777777777");
//                System.out.println( request.getUrl());
//                System.out.println( gatewayContext.getRequest().getFinalUrl());
//                System.out.println("complete_response");
//                System.out.println(response);
//                gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(response));
//            }
//        } catch (Throwable t) {
//            gatewayContext.setThrowable(new ResponseException(ResponseCode.INTERNAL_ERROR));
//            log.error("complete error", t);
//        } finally {
//            gatewayContext.written();
//            ResponseHelper.writeResponse(gatewayContext);
//            System.out.println("complete");
//        }
//    }
}
