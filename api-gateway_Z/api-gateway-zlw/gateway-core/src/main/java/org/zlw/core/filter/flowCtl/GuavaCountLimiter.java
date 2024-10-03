package org.zlw.core.filter.flowCtl;

import com.alibaba.fastjson.JSON;
import com.google.common.util.concurrent.RateLimiter;
import org.apache.commons.lang3.StringUtils;
import org.zlw.common.config.Rule;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.zlw.common.constants.FilterConst.FLOW_CTL_LIMIT_DURATION;
import static org.zlw.common.constants.FilterConst.FLOW_CTL_LIMIT_PERMITS;


/**
 * @DESCRIPTION: 单机限流
 */
public class GuavaCountLimiter {

    private RateLimiter rateLimiter;
    private  double maxPermits;

    public GuavaCountLimiter(double maxPermits) {
        this.maxPermits = maxPermits;
        rateLimiter = RateLimiter.create(maxPermits);
    }
    /**
     * 创建一个具有预热期的速率限制器。预热期是指在速率限制器刚开始使用时，速率限制器允许请求超过其平均速率。
     * 预热结束后按照指定的速度分发许可。
     * 提供预热意味着可以在应用启动或负载增加时，允许一些瞬时的高请求速率，然后逐渐调整到稳定的速率。
     *
     * @param maxPermits           表示每秒的最大许可数量
     * @param warmUpPeriodAsSecond 预热时长
     */
    public GuavaCountLimiter(double maxPermits,long warmUpPeriodAsSecond) {
        this.maxPermits = maxPermits;
        rateLimiter = RateLimiter.create(maxPermits,warmUpPeriodAsSecond, TimeUnit.SECONDS);
    }

    public static ConcurrentHashMap<String,GuavaCountLimiter> resourceRateLimiterMap = new ConcurrentHashMap<String,GuavaCountLimiter>();

    public static GuavaCountLimiter getInstance(String serviceId , Rule.FlowCtlConfig flowCtlConfig){
        if(StringUtils.isEmpty(serviceId) || flowCtlConfig ==null ||
                StringUtils.isEmpty(flowCtlConfig.getValue()) ||
                StringUtils.isEmpty(flowCtlConfig.getConfig()) ||
                StringUtils.isEmpty(flowCtlConfig.getType())){
            return null;
        }
        StringBuffer buffer = new StringBuffer();
        String key = buffer.append(serviceId).append(".").append(flowCtlConfig.getValue()).toString();
        GuavaCountLimiter countLimiter = resourceRateLimiterMap.get(key);
        if(countLimiter == null){
            //获得当前路径对应的流控次数
            Map<String, Integer> configMap = JSON.parseObject(flowCtlConfig.getConfig(), Map.class);
            double permits = configMap.get(FLOW_CTL_LIMIT_PERMITS);
            //每秒频率多少下
            countLimiter = new GuavaCountLimiter(permits);
            resourceRateLimiterMap.putIfAbsent(key,countLimiter);
        }
        return countLimiter;
    }

    /**
     * 改成每秒并发多少下
     * 一个请求默认申请一次
     * @return
     */
    public boolean acquire(int permits){
        boolean success  = rateLimiter.tryAcquire(permits);
        if(success){
            return true;
        }
        return  false;
    }
}
