package org.zlw.core.redis;
import lombok.extern.slf4j.Slf4j;
import redis.clients.jedis.Jedis;
import java.util.*;
/**
 *
 */
@Slf4j
public class JedisUtil {
    private JedisPoolUtil jedisPool = new JedisPoolUtil();
    public Object executeScript(String key, int limit, int expire){
        Jedis jedis = jedisPool.getJedis();
        String lua = buildLuaScript();
        String scriptLoad =jedis.scriptLoad(lua);
        try {
            Object result = jedis.evalsha(scriptLoad, Arrays.asList(key),
                    Arrays.asList(String.valueOf(expire), String.valueOf(limit)));
            return result;
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (jedis != null) {
                try {
                    jedis.close();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
        return null;
    }
    /**
     * ARGV[1]: 过期时间
     * ARGV[2]: 限制次数
     * KEYS[1]: key
     * return: 1:限流通过，0:限流不通过
     * KEYS[1]: 表示Lua脚本执行时传入的第一个键。
     * ARGV[1]: 表示Lua脚本执行时传入的第一个参数，这里是键的过期时间。
     * ARGV[2]: 表示Lua脚本执行时传入的第二个参数，这里是键的最大允许值。
     * @return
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
