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
 *路由过滤器
 * 熔断降级
 */
@Slf4j
@FilterAspect(id=ROUTER_FILTER_ID,
        name = ROUTER_FILTER_NAME,
        order = ROUTER_FILTER_ORDER)
public class RouterFilter implements Filter {
//todo     private static Logger accessLog = LoggerFactory.getLogger("accessLog");
    @Override
    public void doFilter(GatewayContext gatewayContext) throws Exception {

        Optional<Rule.HystrixConfig> hystrixConfig = getHystrixConfig(gatewayContext);
        //没有熔断配置就不走
        if(hystrixConfig.isPresent()){
            routeWithHystrix(gatewayContext,hystrixConfig);
        }else{
            route(gatewayContext,hystrixConfig);
        }
    }

    private static   Optional<Rule.HystrixConfig> getHystrixConfig(GatewayContext gatewayContext){
        Rule rule = gatewayContext.getRule();
        Optional<Rule.HystrixConfig> hystrixConfig = rule.getHystrixConfigs().stream()
                .filter(c-> StringUtils.equals(c.getPath(),
                        gatewayContext.getRequest().getPath()))
                .findFirst();
        return hystrixConfig;
    }


    private  CompletableFuture<Response> route(GatewayContext gatewayContext,
                                               Optional<Rule.HystrixConfig> hystrixConfig){
        Request request = gatewayContext.getRequest().build();
        CompletableFuture<Response> future = AsyncHttpHelper.getInstance().executeRequest(request);
        boolean whenComplete = ConfigLoader.getConfig().isWhenComplete();
        /**
         * 将值写回客户端
         */
        if (whenComplete) {
            future.whenComplete((response, throwable) -> {
                complete(request, response, throwable, gatewayContext,hystrixConfig);
            });
        } else {
            future.whenCompleteAsync((response, throwable) -> {
                complete(request, response, throwable, gatewayContext,hystrixConfig);
            });
        }
        return future;
    }
    private void routeWithHystrix(GatewayContext gatewayContext,Optional<Rule.HystrixConfig> hystrixConfig){
        HystrixCommand.Setter setter =
                HystrixCommand.Setter
                        .withGroupKey(HystrixCommandGroupKey.Factory.
                                asKey(gatewayContext.getUniqueId()))//设置命令组的Key
                        .andCommandKey(HystrixCommandKey.Factory.
                                asKey(gatewayContext.getRequest().getPath()))//设置命令的Key
                        .andThreadPoolPropertiesDefaults(
                                HystrixThreadPoolProperties.Setter().
                                        withCoreSize(hystrixConfig.get().getThreadCoreSize()))//线程池大小
                        .andCommandPropertiesDefaults(HystrixCommandProperties.Setter()
                                .withExecutionIsolationStrategy(HystrixCommandProperties.
                                        ExecutionIsolationStrategy.THREAD)// 设置隔离策略为线程隔离。
                        //超时时间
                                .withExecutionTimeoutInMilliseconds(hystrixConfig.get()
                                        .getTimeoutInMilliseconds())//设置执行超时时间
                                .withExecutionIsolationThreadInterruptOnTimeout(true)//超时后中断执行线程。
                                .withExecutionTimeoutEnabled(true)//启用超时功能
                                );
/**
 * 匿名内部类：执行熔断降级
 */
        Object result     = new HystrixCommand<Object>(setter) {
            @Override
            protected Object run() throws Exception {
                route(gatewayContext,hystrixConfig).get();//判断是否异常
                return "成功";
            }

            /**
             * 超时？？？？？？？
             * @return
             */
            @Override
            protected Object getFallback(){
                   System.err.println("Fallback triggered due to: " + getExecutionException());
                gatewayContext.setResponse( GatewayResponse.buildGatewayResponse("服务暂时不可用，请稍后重试。"));
                gatewayContext.written();
                ResponseHelper.writeResponse(gatewayContext);
                System.out.println("服务暂时不可用，请稍后重试。");
                return "服务暂时不可用，请稍后重试。";
            }
        }.execute();

    }




    private void complete(Request request,
                          Response response,
                          Throwable throwable,
                          GatewayContext gatewayContext,Optional<Rule.HystrixConfig> hystrixConfig) {
        gatewayContext.releaseRequest();

        Rule rule = gatewayContext.getRule();
//        int currentRetryTimes = gatewayContext.getCurrentRetryTimes();
//        int confRetryTimes = rule.getRetryConfig().getTimes();
        //todo 重试-有用的
//        if ((throwable instanceof TimeoutException
//                || throwable instanceof IOException)
//                && currentRetryTimes<=confRetryTimes && !hystrixConfig.isPresent()) {
//            doRetry(gatewayContext,currentRetryTimes);
//            return;
//        }

        try {
            if (Objects.nonNull(throwable)) {
                String url = request.getUrl();
                if (throwable instanceof TimeoutException) {
                    log.warn("complete time out {}", url);
                    gatewayContext.setThrowable(new ResponseException(ResponseCode.REQUEST_TIMEOUT));
                    gatewayContext.setResponse(GatewayResponse.buildGatewayResponse(ResponseCode.REQUEST_TIMEOUT));
                } else {
                    gatewayContext.setThrowable(new ConnectException(throwable,
                            gatewayContext.getUniqueId(),
                            url, ResponseCode.HTTP_RESPONSE_ERROR));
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
            /**
             * 结束请求后打印访问日志
             */
            //todo 访问日志
//            accessLog.info("{} {} {} {} {} {} {}",
//                    System.currentTimeMillis() - gatewayContext.getRequest().getBeginTime(),//耗时
//                    gatewayContext.getRequest().getClientIp(),//客户端ip
//                    gatewayContext.getRequest().getUniqueId(),//唯一id
//                    gatewayContext.getRequest().getMethod(),//请求方法
//                    gatewayContext.getRequest().getPath(),//请求路径
//                    gatewayContext.getResponse().getHttpResponseStatus().code(),//返回的状态码
//                    gatewayContext.getResponse().getFutureResponse().getResponseBodyAsBytes().length);//大小
        }


    }


    private void doRetry(GatewayContext gatewayContext,int retryTimes){
        System.out.println("当前重试次数为"+retryTimes);
        gatewayContext.setCurrentRetryTimes(retryTimes+1);
        try {
            doFilter(gatewayContext);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}


