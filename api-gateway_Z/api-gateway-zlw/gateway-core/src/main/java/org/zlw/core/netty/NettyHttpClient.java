package org.zlw.core.netty;

import io.netty.buffer.PooledByteBufAllocator;
import io.netty.channel.EventLoopGroup;
import lombok.extern.slf4j.Slf4j;
import org.asynchttpclient.AsyncHttpClient;
import org.asynchttpclient.DefaultAsyncHttpClient;
import org.asynchttpclient.DefaultAsyncHttpClientConfig;
import org.zlw.core.Config;
import org.zlw.core.LifeCycle;
import org.zlw.core.helper.AsyncHttpHelper;


import java.io.IOException;
/**
 * NettyHttpClient 类负责创建和管理基于Netty的异步HTTP客户端。
 * 它实现了LifeCycle接口，以提供初始化、启动和关闭客户端的方法。
 */
@Slf4j
public class NettyHttpClient implements LifeCycle {
    // 配置对象,包含HTTP客户端的配置参数
    private final Config config;
    //Netty的事件循环组，用于处理客户端的网络事件
    private final EventLoopGroup eventLoopGroupWoker;
    // 异步HTTP客户端实例
    private AsyncHttpClient asyncHttpClient;
    /**
     * 构造函数，创建NettyHttpClient的实例。
     * @param config           包含客户端配置的对象。
     * @param eventLoopGroupWoker 用于客户端事件处理的Netty事件循环组。
     */
    public NettyHttpClient(Config config, EventLoopGroup eventLoopGroupWoker) {
        this.config = config;
        this.eventLoopGroupWoker = eventLoopGroupWoker;
        init();
    }
    /**
     * 初始化异步HTTP客户端，设置其配置参数。
     */
    @Override
    public void init() {
        // 创建异步HTTP客户端配置的构建器
        DefaultAsyncHttpClientConfig.Builder builder = new DefaultAsyncHttpClientConfig.Builder()
                .setEventLoopGroup(eventLoopGroupWoker)//设置事件循环组
                .setConnectTimeout(config.getHttpConnectTimeout())//设置连接超时时间
                .setRequestTimeout(config.getHttpRequestTimeout())//设置请求超时时间
                .setMaxRedirects(config.getHttpMaxRequestRetry())//设置最大重定向次数
                .setAllocator(PooledByteBufAllocator.DEFAULT) //池化的byteBuf分配器，提升性能
                .setCompressionEnforced(true)//强制启用压缩
                .setMaxConnections(config.getHttpMaxConnections())//设置最大连接数
                .setMaxConnectionsPerHost(config.getHttpConnectionsPerHost())//设置每个主机的最大连接数
                .setPooledConnectionIdleTimeout(config.getHttpPooledConnectionIdleTimeout());//设置连接池中连接的空闲时间
        this.asyncHttpClient = new DefaultAsyncHttpClient(builder.build());//创建异步HTTP客户端
    }
    @Override
    public void start() {
        // 使用AsyncHttpHelper单例模式初始化异步HTTP客户端
        AsyncHttpHelper.getInstance().initialized(asyncHttpClient);
    }
    @Override
    public void shutdown() {
        // 如果客户端实例不为空，则尝试关闭它
        if (asyncHttpClient != null) {
            try {
                // 关闭客户端，并处理可能的异常
                this.asyncHttpClient.close();
            } catch (IOException e) {
                // 记录关闭时发生的错误
                log.error("NettyHttpClient shutdown error", e);
            }
        }
    }
}
