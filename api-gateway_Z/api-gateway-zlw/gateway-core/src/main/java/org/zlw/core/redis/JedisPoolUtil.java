package org.zlw.core.redis;
import lombok.extern.slf4j.Slf4j;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Jedis 连接池单例工具，参数来自 classpath 下的 gateway.properties
 */
@Slf4j
public class JedisPoolUtil {

    private static JedisPool jedisPool = null;
    private static final Lock LOCK = new ReentrantLock();

    private String host;
    private int port;
    private int maxTotal;
    private int maxIdle;
    private int minIdle;

    private void initialConfig() {
        try {
            Properties prop = new Properties();
            prop.load(Thread.currentThread().getContextClassLoader().getResourceAsStream("gateway.properties"));
            host = prop.getProperty("redis.host");
            port = Integer.parseInt(prop.getProperty("redis.port"));
            maxTotal = Integer.parseInt(prop.getProperty("redis.maxTotal"));
            maxIdle = Integer.parseInt(prop.getProperty("redis.maxIdle"));
            minIdle = Integer.parseInt(prop.getProperty("redis.minIdle"));
        } catch (Exception e) {
            log.error("parse gateway.properties error", e);
        }
    }

    /**
     * 初始化 Redis 连接池（进程内仅初始化一次）
     */
    private void initialPool() {
        LOCK.lock();
        try {
            if (jedisPool != null) {
                return;
            }
            initialConfig();
            JedisPoolConfig config = new JedisPoolConfig();
            config.setMaxTotal(maxTotal);
            config.setMaxIdle(maxIdle);
            config.setMinIdle(minIdle);
            jedisPool = new JedisPool(config, host, port);
            log.info("redis pool initialized: {}:{}", host, port);
        } catch (Exception e) {
            log.error("init redis pool failed", e);
        } finally {
            LOCK.unlock();
        }
    }

    public Jedis getJedis() {
        if (jedisPool == null) {
            initialPool();
        }
        try {
            if (jedisPool != null) {
                return jedisPool.getResource();
            }
        } catch (Exception e) {
            log.error("getJedis error: {}", e.getMessage());
        }
        return null;
    }
}
