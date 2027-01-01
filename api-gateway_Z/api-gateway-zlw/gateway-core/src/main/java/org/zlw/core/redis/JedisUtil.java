package org.zlw.core.redis;
import lombok.extern.slf4j.Slf4j;
import redis.clients.jedis.Jedis;
import java.util.Arrays;

/**
 * 基于 Redis + Lua 脚本的分布式限流工具
 */
@Slf4j
public class JedisUtil {

    private JedisPoolUtil jedisPool = new JedisPoolUtil();

    /**
     * 执行限流 Lua 脚本
     * @param key 限流计数键
     * @param limit 窗口内允许的最大请求数
     * @param expire 窗口时长（秒）
     * @return 1 表示放行，0 表示被限流，异常时返回 null（放行语义由调用方决定）
     */
    public Object executeScript(String key, int limit, int expire){
        Jedis jedis = jedisPool.getJedis();
        if (jedis == null) {
            log.error("redis jedis is null, key={}", key);
            return null;
        }
        try {
            String scriptLoad = jedis.scriptLoad(buildLuaScript());
            return jedis.evalsha(scriptLoad, Arrays.asList(key),
                    Arrays.asList(String.valueOf(expire), String.valueOf(limit)));
        } catch (Exception e) {
            log.error("execute redis limit script error, key={}", key, e);
        } finally {
            try {
                jedis.close();
            } catch (Exception e) {
                log.warn("close jedis error", e);
            }
        }
        return null;
    }

    /**
     * ARGV[1]: 过期时间（秒）；ARGV[2]: 限制次数；KEYS[1]: 计数键
     * return: 1 限流通过，0 限流不通过
     */
    private static String buildLuaScript() {
        String lua = "local num = redis.call('incr', KEYS[1])\n" +
                "if tonumber(num) == 1 then\n" +
                "\tredis.call('expire', KEYS[1], ARGV[1])\n" +
                "\treturn 1\n" +
                "elseif tonumber(num) > tonumber(ARGV[2]) then\n" +
                "\treturn 0\n" +
                "else \n" +
                "\treturn 1\n" +
                "end\n";
        return lua;
    }
}
