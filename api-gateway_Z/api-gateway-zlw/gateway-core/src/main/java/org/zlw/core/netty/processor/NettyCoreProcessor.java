package org.zlw.core.netty.processor;

import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.util.ReferenceCountUtil;
import lombok.extern.slf4j.Slf4j;
import org.zlw.common.enums.ResponseCode;
import org.zlw.common.exception.BaseException;
import org.zlw.common.exception.ResponseException;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.context.HttpRequestWrapper;
import org.zlw.core.filter.FilterFactory;
import org.zlw.core.filter.GatewayFilterChainFactory;
import org.zlw.core.helper.RequestHelper;
import org.zlw.core.helper.ResponseHelper;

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
            // 执行过滤器责任链，最终由 RouterFilter 完成转发
            filterFactory.buildFilterChain(gatewayContext).doFilter(gatewayContext);
        } catch (BaseException e) {
            // 业务类拒绝（400/401/404/429 等）属预期行为，记 WARN；网关内部错误才记 ERROR
            log.warn("process rejected {} {}", e.getCode().getCode(), e.getCode().getMessage());
            FullHttpResponse httpResponse = ResponseHelper.getHttpResponse(e.getCode());
            doWriteAndRelease(ctx, request, httpResponse);
        } catch (Throwable t) {
            log.error("process unknown error", t);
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
        ctx.writeAndFlush(httpResponse)
                .addListener(ChannelFutureListener.CLOSE); //释放资源后关闭channel
        ReferenceCountUtil.release(request);
    }
}
