package org.zlw.core.filter.router;
import com.netflix.hystrix.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.asynchttpclient.Request;
import org.asynchttpclient.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.zlw.common.config.Rule;
import org.zlw.common.enums.ResponseCode;
import org.zlw.common.exception.ConnectException;
import org.zlw.common.exception.ResponseException;
import org.zlw.core.ConfigLoader;
import org.zlw.core.context.GatewayContext;
import org.zlw.core.filter.Filter;
import org.zlw.core.filter.FilterAspect;
import org.zlw.core.helper.AsyncHttpHelper;
import org.zlw.core.helper.ResponseHelper;
import org.zlw.core.response.GatewayResponse;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import static org.zlw.common.constants.FilterConst.*;

/**
 * 路由转发过滤器（责任链最后一环），支持 Hystrix 熔断降级、超时/IO 异常自动重试与访问日志。
 */
@Slf4j
@FilterAspect(id=ROUTER_FILTER_ID,
        name = ROUTER_FILTER_NAME,
        order = ROUTER_FILTER_ORDER)
public class RouterFilter implements Filter {

    /** 访问日志，独立输出到 logs/access.log（见 log4j2.xml 中 accessLog 配置） */
    private static final Logger accessLog = LoggerFactory.getLogger("accessLog");

    private static final String DEFAULT_FALLBACK_RESPONSE = "服务暂时不可用，请稍后重试。";

    @Override
    public void doFilter(GatewayContext gatewayContext) throws Exception {
        Optional<Rule.HystrixConfig> hystrixConfig = getHystrixConfig(gatewayContext);
        // 配置了熔断规则则走 Hystrix 隔离执行，否则直接异步转发
        if(hystrixConfig.isPresent()){
            routeWithHystrix(gatewayContext, hystrixConfig);
        }else{
            route(gatewayContext, hystrixConfig);
        }
    }

    /**
     * 查找与当前请求路径匹配的熔断配置
     */
    private Optional<Rule.HystrixConfig> getHystrixConfig(GatewayContext gatewayContext){
        Rule rule = gatewayContext.getRule();
        if(rule.getHystrixConfigs() == null){
            return Optional.empty();
        }
        return rule.getHystrixConfigs().stream()
                .filter(c-> StringUtils.equals(c.getPath(), gatewayContext.getRequest().getPath()))
                .findFirst();
    }

    /**
     * 异步转发请求，并在完成后写回响应
     */
    private CompletableFuture<Response> route(GatewayContext gatewayContext,
                                              Optional<Rule.HystrixConfig> hystrixConfig){
        Request request = gatewayContext.getRequest().build();
        CompletableFuture<Response> future = AsyncHttpHelper.getInstance().executeRequest(request);
        boolean whenComplete = ConfigLoader.getConfig().isWhenComplete();
        if (whenComplete) {
            future.whenComplete((response, throwable) ->
                    complete(request, response, throwable, gatewayContext, hystrixConfig));
        } else {
            future.whenCompleteAsync((response, throwable) ->
                    complete(request, response, throwable, gatewayContext, hystrixConfig));
        }
        return future;
    }

    /**
     * 通过 Hystrix 线程隔离执行转发，超时或异常时返回降级响应
     */
    private void routeWithHystrix(GatewayContext gatewayContext, Optional<Rule.HystrixConfig> hystrixConfig){
        Rule.HystrixConfig config = hystrixConfig.get();
        HystrixCommand.Setter setter =
                HystrixCommand.Setter
                        .withGroupKey(HystrixCommandGroupKey.Factory.asKey(gatewayContext.getUniqueId()))
                        .andCommandKey(HystrixCommandKey.Factory.asKey(gatewayContext.getRequest().getPath()))
                        .andThreadPoolPropertiesDefaults(
                                HystrixThreadPoolProperties.Setter()
                                        .withCoreSize(config.getThreadCoreSize()))
                        .andCommandPropertiesDefaults(HystrixCommandProperties.Setter()
                                .withExecutionIsolationStrategy(HystrixCommandProperties.ExecutionIsolationStrategy.THREAD)
                                .withExecutionTimeoutInMilliseconds(config.getTimeoutInMilliseconds())
                                .withExecutionIsolationThreadInterruptOnTimeout(true)
                                .withExecutionTimeoutEnabled(true));

        new HystrixCommand<Object>(setter) {
            @Override
            protected Object run() throws Exception {
                route(gatewayContext, hystrixConfig).get();
                return "成功";
            }

            @Override
            protected Object getFallback(){
                log.warn("hystrix fallback triggered, path={}, cause={}",
                        gatewayContext.getRequest().getPath(),
                        getExecutionException() == null ? "unknown" : getExecutionException().getMessage());
                String fallback = StringUtils.isNotBlank(config.getFallbackResponse())
                        ? config.getFallbackResponse() : DEFAULT_FALLBACK_RESPONSE;
                gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(fallback));
                gatewayContext.written();
                ResponseHelper.writeResponse(gatewayContext);
                return fallback;
            }
        }.execute();
    }

    /**
     * 上游响应完成后：处理重试、异常转换，并写回响应与访问日志
     */
    private void complete(Request request,
                          Response response,
                          Throwable throwable,
                          GatewayContext gatewayContext,
                          Optional<Rule.HystrixConfig> hystrixConfig) {
        Rule rule = gatewayContext.getRule();

        // 超时或 IO 异常时按配置重试；必须在释放请求之前判断，且配置了熔断的路径由 Hystrix 负责降级、不再重试
        int currentRetryTimes = gatewayContext.getCurrentRetryTimes();
        int confRetryTimes = rule.getRetryConfig() == null ? 0 : rule.getRetryConfig().getTimes();
        if ((throwable instanceof TimeoutException || throwable instanceof IOException)
                && currentRetryTimes < confRetryTimes && !hystrixConfig.isPresent()) {
            log.warn("request to {} failed ({}), retry {}/{}",
                    request.getUrl(), throwable.getClass().getSimpleName(),
                    currentRetryTimes + 1, confRetryTimes);
            doRetry(gatewayContext, currentRetryTimes);
            return;
        }

        gatewayContext.releaseRequest();

        try {
            if (Objects.nonNull(throwable)) {
                String url = request.getUrl();
                if (throwable instanceof TimeoutException) {
                    log.warn("complete time out {}", url);
                    gatewayContext.setThrowable(new ResponseException(ResponseCode.REQUEST_TIMEOUT));
                    gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(ResponseCode.REQUEST_TIMEOUT));
                } else {
                    gatewayContext.setThrowable(new ConnectException(throwable,
                            gatewayContext.getUniqueId(), url, ResponseCode.HTTP_RESPONSE_ERROR));
                    gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(ResponseCode.HTTP_RESPONSE_ERROR));
                }
            } else {
                gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(response));
            }
        } catch (Throwable t) {
            gatewayContext.setThrowable(new ResponseException(ResponseCode.INTERNAL_ERROR));
            gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(ResponseCode.INTERNAL_ERROR));
            log.error("complete error", t);
        } finally {
            gatewayContext.written();
            ResponseHelper.writeResponse(gatewayContext);
            // 请求结束后输出访问日志：耗时 客户端IP uniqueId 方法 路径 状态码 响应大小
            try {
                accessLog.info("{} {} {} {} {} {} {}",
                        System.currentTimeMillis() - gatewayContext.getRequest().getBeginTime(),
                        gatewayContext.getRequest().getClientIp(),
                        gatewayContext.getRequest().getUniqueId(),
                        gatewayContext.getRequest().getMethod(),
                        gatewayContext.getRequest().getPath(),
                        gatewayContext.getResponse().getHttpResponseStatus().code(),
                        gatewayContext.getResponse().getFutureResponse() == null ? 0
                                : gatewayContext.getResponse().getFutureResponse().getResponseBodyAsBytes().length);
            } catch (Exception e) {
                log.warn("write access log error", e);
            }
        }
    }

    /**
     * 重新执行路由过滤器链
     */
    private void doRetry(GatewayContext gatewayContext, int retryTimes){
        gatewayContext.setCurrentRetryTimes(retryTimes + 1);
        try {
            doFilter(gatewayContext);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
