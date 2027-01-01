package org.zlw.core.filter.flowCtl;

import lombok.extern.slf4j.Slf4j;
import org.zlw.core.redis.JedisUtil;

/**
 * @PROJECT_NAME: api-gateway
 * @DESCRIPTION: 使用Redis实现分布式限流
 */
@Slf4j
public class RedisCountLimiter {
    protected JedisUtil jedisUtil;
    public RedisCountLimiter(JedisUtil jedisUtil) {
        this.jedisUtil = jedisUtil;
    }
    private static  final  int SUCCESS_RESULT = 1;
    private static  final  int FAILED_RESULT = 0;

    /**
     * 执行限流
     * @param key
     * @param limit
     * @param expire
     * @return
     */
    public  boolean doFlowCtl(String key,int limit,int expire){
        try {
            Object object = jedisUtil.executeScript(key,limit,expire);
            if(object == null){
                // Redis 异常时放行（fail-open），避免限流组件故障阻断全部请求
                return true;
            }
            Long result = Long.valueOf(object.toString());
            if(FAILED_RESULT == result){
                return  false;
            }
        }
        catch (Exception e){
            log.error("distributed flow ctl error, key={}", key, e);
            return true;
        }
        return true;
    }




}
